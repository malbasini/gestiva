package com.gestiva.accounting.v2.asset;

import com.gestiva.accounting.v2.journal.service.JournalEntryService;
import com.gestiva.accounting.v2.journal.web.JournalEntryForm;
import com.gestiva.accounting.v2.journal.web.JournalEntryLineForm;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixedAssetService {
    public static final String CAPITALIZATION = "FIXED_ASSET_CAPITALIZATION";
    private static final String DEPRECIATION = "FIXED_ASSET_DEPRECIATION";
    private static final String DISPOSAL = "FIXED_ASSET_DISPOSAL";
    private static final String DISPOSAL_REVERSAL = "FIXED_ASSET_DISPOSAL_REVERSAL";
    private static final String DEPRECIATION_REVERSAL = "FIXED_ASSET_DEPRECIATION_REVERSAL";
    private static final int PAGE_SIZE = 50;
    private static final String ASSETS = """
            SELECT a.*, ao.acquisition_date AS origin_date, ao.document_reference AS origin_document, ao.reason AS origin_reason, i.id AS invoice_id, i.invoice_number, l.line_no,
                   c.entry_number AS capitalization_number,
                   disposal_journal.id AS disposal_entry_id, disposal_journal.entry_date AS disposal_date,
                   disposal_journal.entry_number AS disposal_number, disposal.loss_amount,
                   COALESCE((
                       SELECT SUM(j.total_debit) FROM fixed_asset_depreciation d
                       JOIN journal_entry j ON j.id=d.journal_entry_id
                            AND j.tenant_id=a.tenant_id AND j.company_id=a.company_id
                       WHERE d.asset_id=a.id
                         AND NOT EXISTS (SELECT 1 FROM fixed_asset_depreciation_reversal r WHERE r.original_entry_id=j.id)
                   ), 0.00) AS accumulated
            FROM fixed_asset a
            LEFT JOIN fixed_asset_origin ao ON ao.asset_id=a.id
                 AND ao.tenant_id=a.tenant_id AND ao.company_id=a.company_id
                 AND a.origin_type='DIRECT_ACQUISITION'
            LEFT JOIN supplier_invoice_line l ON l.id=a.invoice_line_id AND l.tenant_id=a.tenant_id
            LEFT JOIN supplier_invoice i ON i.id=l.supplier_invoice_id AND i.tenant_id=a.tenant_id AND i.company_id=a.company_id
            JOIN journal_entry c ON c.id=a.capitalization_entry_id AND c.tenant_id=a.tenant_id AND c.company_id=a.company_id
            LEFT JOIN fixed_asset_disposal disposal ON disposal.asset_id=a.id AND NOT EXISTS (
                SELECT 1 FROM fixed_asset_disposal_reversal r WHERE r.original_entry_id=disposal.journal_entry_id
            )
            LEFT JOIN journal_entry disposal_journal ON disposal_journal.id=disposal.journal_entry_id
                 AND disposal_journal.tenant_id=a.tenant_id AND disposal_journal.company_id=a.company_id
            WHERE a.tenant_id=? AND a.company_id=?
              AND ((a.origin_type='SUPPLIER_INVOICE' AND i.id IS NOT NULL)
                OR (a.origin_type='DIRECT_ACQUISITION' AND a.invoice_line_id IS NULL
                    AND ao.asset_id IS NOT NULL AND ao.counterpart_account_id IS NOT NULL))
            """;
    private static final String ELIGIBLE_LINES = """
            SELECT i.id AS invoice_id, i.invoice_number, i.invoice_date, l.id AS line_id, l.line_no,
                   l.description, l.line_subtotal, a.id AS asset_id
            FROM supplier_invoice i
            JOIN supplier_invoice_line l ON l.supplier_invoice_id=i.id AND l.tenant_id=i.tenant_id
            LEFT JOIN fixed_asset a ON a.invoice_line_id=l.id AND a.tenant_id=i.tenant_id AND a.company_id=i.company_id
            WHERE i.tenant_id=? AND i.company_id=? AND i.id=?
              AND i.status='REGISTERED' AND i.currency_code='EUR' AND l.line_subtotal>0
              AND EXISTS (
                  SELECT 1 FROM item it
                  WHERE it.id=l.item_id
                    AND it.tenant_id=i.tenant_id
                    AND it.item_type='SERVICE'
              )
              AND NOT EXISTS (
                 SELECT 1 FROM credit_note n
                 JOIN credit_note_line nl ON nl.credit_note_id=n.id AND nl.tenant_id=n.tenant_id AND nl.company_id=n.company_id
                 WHERE n.tenant_id=i.tenant_id AND n.company_id=i.company_id AND n.original_invoice_id=i.id
                   AND n.credit_note_type='SUPPLIER' AND n.status='REGISTERED' AND nl.original_invoice_line_id=l.id
              )
            """;

    public record InvoiceLine(long invoiceId, String invoiceNumber, LocalDate invoiceDate, long id,
                              int lineNumber, String description, BigDecimal cost, Long assetId) {}

    public record Disposal(long entryId, String entryNumber, LocalDate date, BigDecimal loss) {}

    public record ReversedDisposal(long originalEntryId, String originalEntryNumber, long reversalEntryId,
                                   String reversalEntryNumber, LocalDate date) {}

    public record Asset(long id, Long invoiceId, String invoiceNumber, Integer invoiceLine,
                        String originType, java.time.LocalDate acquisitionDate, String documentReference, String acquisitionReason, String description,
                        BigDecimal cost, LocalDate inServiceDate, int lifeMonths, long assetAccountId,
                        long fundAccountId, long expenseAccountId, long capitalizationEntryId,
                        String capitalizationNumber, BigDecimal accumulated, Disposal disposal) {
        public BigDecimal carryingAmount() { return disposal == null ? cost.subtract(accumulated) : BigDecimal.ZERO; }
        public BigDecimal fundBalance() { return disposal == null ? accumulated : BigDecimal.ZERO; }

        LocalDate periodEnd(int number) {
            return YearMonth.from(inServiceDate).plusMonths(number - 1L).atEndOfMonth();
        }

        BigDecimal installmentAmount(int number) {
            return accruedAt(number).subtract(accruedAt(number - 1));
        }

        // Round the cumulative amount so the last quota closes at the original cost.
        private BigDecimal accruedAt(int number) {
            return cost.multiply(BigDecimal.valueOf(number))
                    .divide(BigDecimal.valueOf(lifeMonths), 2, RoundingMode.HALF_UP);
        }
    }

    public record Installment(int number, LocalDate date, BigDecimal amount, Long entryId, String entryNumber) {}

    public record ReversedInstallment(Installment original, long reversalEntryId, String reversalEntryNumber) {}

    public record Page(List<Asset> assets, boolean hasNext, List<InvoiceLine> invoiceLines, Asset selected,
                       List<Installment> posted, Installment next, List<ReversedInstallment> reversed,
                       List<ReversedDisposal> disposalHistory) {
        public boolean canReverse(long entryId) {
            return selected != null && selected.disposal() == null
                    && !posted.isEmpty() && posted.getLast().entryId() == entryId;
        }

        public LocalDate earliestDisposalDate() {
            return FixedAssetService.earliestDisposalDate(selected, posted);
        }
    }

    private record Scope(long tenant, long company) {}
    private record AccountSpec(String code, String name, String type, String nature, String parent) {}
    private static final AccountSpec ASSET_ACCOUNT =
            new AccountSpec("1500", "Immobilizzazioni materiali", "ASSET", "DEBIT", "1000");
    private static final AccountSpec FUND_ACCOUNT =
            new AccountSpec("1590", "Fondo ammortamento immobilizzazioni materiali", "ASSET", "CREDIT", "1000");
    private static final AccountSpec DEPRECIATION_ACCOUNT =
            new AccountSpec("5400", "Ammortamenti immobilizzazioni materiali", "COST", "DEBIT", "5000");

    private static final AccountSpec DISPOSAL_LOSS_ACCOUNT =
            new AccountSpec("5500", "Minusvalenze da dismissione cespiti", "COST", "DEBIT", "5000");

    private final JdbcTemplate jdbc;
    private final JournalEntryService journalEntries;
    private final FixedAssetCategoryService categories;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public FixedAssetService(JdbcTemplate jdbc, JournalEntryService journalEntries,
                             TenantContext tenantContext, CompanyContext companyContext,
                               FixedAssetCategoryService categories) {
        this.categories = categories;
        this.jdbc = jdbc;
        this.journalEntries = journalEntries;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    // Diagnostic presentation only: capitalization still uses ELIGIBLE_LINES
    // and the original transactional validations, without any relaxed predicate.
    public record InvoiceLineExclusion(int lineNumber, String description, List<String> reasons) {}

    public record InvoiceEligibility(String invoiceNumber, String currency, int lineCount,
                                     List<InvoiceLineExclusion> excluded) {}

    @Transactional(readOnly = true)
    public InvoiceEligibility invoiceEligibility(long invoiceId) {
        Scope scope = scope();
        var header = jdbc.query("""
                SELECT invoice_number, currency_code
                FROM supplier_invoice
                WHERE tenant_id=? AND company_id=? AND id=?
                """, (rs, row) -> new InvoiceEligibility(rs.getString("invoice_number"),
                        rs.getString("currency_code"), 0, List.of()),
                scope.tenant(), scope.company(), invoiceId);
        if (header.isEmpty()) {
            return null;
        }
        var diagnostics = jdbc.query("""
                SELECT l.line_no, l.description,
                       (i.status='REGISTERED') AS registered,
                       (i.currency_code='EUR') AS euro,
                       (l.line_subtotal>0) AS positive_amount,
                       it.item_type,
                       (it.item_type='SERVICE') AS service_item,
                       EXISTS (
                           SELECT 1 FROM credit_note n
                           JOIN credit_note_line nl ON nl.credit_note_id=n.id
                               AND nl.tenant_id=n.tenant_id AND nl.company_id=n.company_id
                           WHERE n.tenant_id=i.tenant_id AND n.company_id=i.company_id
                             AND n.original_invoice_id=i.id
                             AND n.credit_note_type='SUPPLIER' AND n.status='REGISTERED'
                             AND nl.original_invoice_line_id=l.id
                       ) AS registered_credit_note
                FROM supplier_invoice i
                JOIN supplier_invoice_line l ON l.supplier_invoice_id=i.id AND l.tenant_id=i.tenant_id
                LEFT JOIN item it ON it.id=l.item_id AND it.tenant_id=i.tenant_id
                WHERE i.tenant_id=? AND i.company_id=? AND i.id=?
                ORDER BY l.line_no
                """, (rs, row) -> {
                    var reasons = new ArrayList<String>();
                    if (!rs.getBoolean("registered")) {
                        reasons.add("Fattura non registrata.");
                    }
                    if (!rs.getBoolean("euro")) {
                        reasons.add("Valuta diversa da EUR.");
                    }
                    if (!rs.getBoolean("positive_amount")) {
                        reasons.add("Imponibile non positivo.");
                    }
                    if (!rs.getBoolean("service_item")) {
                        String itemType = rs.getString("item_type");
                        reasons.add(itemType == null
                                ? "Articolo non disponibile."
                                : "PRODUCT".equals(itemType)
                                    ? "Articolo di magazzino: la capitalizzazione da fattura non gestisce ancora lo scarico delle giacenze."
                                    : "Tipologia articolo non supportata: il flusso attuale richiede un articolo di servizio.");
                    }
                    if (rs.getBoolean("registered_credit_note")) {
                        reasons.add("Riga collegata a una nota di credito fornitore registrata.");
                    }
                    return new InvoiceLineExclusion(rs.getInt("line_no"), rs.getString("description"),
                            List.copyOf(reasons));
                }, scope.tenant(), scope.company(), invoiceId);
        var invoice = header.getFirst();
        return new InvoiceEligibility(invoice.invoiceNumber(), invoice.currency(), diagnostics.size(),
                diagnostics.stream().filter(line -> !line.reasons().isEmpty()).toList());
    }

    // UI preview only. Uses the same source-account resolver as capitalize(),
    // without locks, journal posting, or writes.
    @Transactional(readOnly = true)
    public String invoicePurchaseAccountLabel(long invoiceId) {
        Scope s = scope();
        long accountId = purchaseAccount(s, invoiceId);
        return jdbc.query("""
                SELECT code, name FROM account
                WHERE tenant_id=? AND company_id=? AND id=?
                """, (rs, row) -> rs.getString("code") + " - " + rs.getString("name"),
                s.tenant(), s.company(), accountId).stream().findFirst()
                .orElseThrow(() -> new BusinessException("Conto di costo della fattura non disponibile."));
    }

    @Transactional(readOnly = true)
    public Page view(int page, Long invoiceId, Long assetId) {
        Scope scope = scope();
        var assets = jdbc.query(ASSETS + " ORDER BY a.id DESC LIMIT ? OFFSET ?", this::asset,
                scope.tenant(), scope.company(), PAGE_SIZE + 1, (long) page * PAGE_SIZE);
        var invoiceLines = invoiceId == null ? List.<InvoiceLine>of() : jdbc.query(
                ELIGIBLE_LINES + " ORDER BY l.line_no", this::invoiceLine, scope.tenant(), scope.company(), invoiceId);
        Asset selected = assetId == null ? null : requireAsset(scope, assetId, false);
        List<Installment> posted = selected == null ? List.of() : postedInstallments(scope, selected.id());
        return new Page(List.copyOf(assets.subList(0, Math.min(assets.size(), PAGE_SIZE))), assets.size() > PAGE_SIZE,
                invoiceLines, selected, posted, selected == null ? null : nextInstallment(selected, posted),
                selected == null ? List.of() : reversedInstallments(scope, selected.id()),
                selected == null ? List.of() : reversedDisposals(scope, selected.id()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long capitalize(long invoiceId, long lineId, String description, LocalDate inService, int lifeMonths) {
        return capitalize(invoiceId, lineId, description,
                inService, lifeMonths, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long capitalize(long invoiceId, long lineId,
                           String description, LocalDate inService,
                           Integer requestedLifeMonths, Long categoryId) {

        Scope scope = scope();
        String name = description == null ? "" : description.strip();
        if (name.isBlank() || name.length() > 180 || inService == null
                || inService.getYear() < 1000 || inService.getYear() > 9999
                || (requestedLifeMonths != null
                    && (requestedLifeMonths < 1 || requestedLifeMonths > 600))) {
            throw new BusinessException("Indica una descrizione, la data di entrata in funzione e una durata da 1 a 600 mesi.");
        }

        // Lock in the same order used by supplier credit note registration.
        if (jdbc.queryForList("""
                SELECT id FROM supplier_invoice WHERE tenant_id=? AND company_id=? AND id=? FOR UPDATE
                """, Long.class, scope.tenant(), scope.company(), invoiceId).isEmpty()) {
            throw new BusinessException("Fattura non disponibile nella società selezionata.");
        }
        var line = jdbc.query(ELIGIBLE_LINES + " AND l.id=?", this::invoiceLine,
                        scope.tenant(), scope.company(), invoiceId, lineId).stream().findFirst()
                .orElseThrow(() -> new BusinessException("La riga non è capitalizzabile. Verifica registrazione, valuta, tipologia articolo e note di credito."));
        if (line.assetId() != null) {
            Asset existing = requireAsset(scope, line.assetId(), false);
            Long existingCategory = jdbc.queryForObject("""
                    SELECT category_id FROM fixed_asset
                    WHERE tenant_id=? AND company_id=? AND id=?
                    """, Long.class, scope.tenant(), scope.company(), existing.id());

            if (existing.description().equals(name)
                    && existing.inServiceDate().equals(inService)
                    && (requestedLifeMonths == null
                        || existing.lifeMonths() == requestedLifeMonths)
                    && java.util.Objects.equals(existingCategory, categoryId)) {
                return existing.id();
            }
            throw new BusinessException("La riga è già collegata a un cespite.");
        }
        if (inService.isBefore(line.invoiceDate())) {
            throw new BusinessException("L’entrata in funzione deve decorrere dalla data fattura.");
        }
        if (categoryId == null || categoryId <= 0) {
            throw new BusinessException(
                    "Seleziona una categoria cespite attiva.");
        }

        FixedAssetCategoryService.Category configuration =
                categories.requireForCapitalization(categoryId);

        int lifeMonths = requestedLifeMonths == null
                ? configuration.defaultUsefulLifeMonths()
                : requestedLifeMonths;

        if (inService.plusMonths(lifeMonths - 1L).getYear() > 9999
                || line.cost().compareTo(BigDecimal.valueOf(lifeMonths, 2)) < 0) {
            throw new BusinessException("Verifica la durata. Il piano deve terminare entro l’anno 9999 e ogni quota deve valere almeno un centesimo.");
        }

        long sourceAccount = purchaseAccount(scope, invoiceId);
        // Keep account creation for concurrent capitalizations in this company serial.
        jdbc.queryForObject("SELECT id FROM company WHERE tenant_id=? AND id=? FOR UPDATE", Long.class,
                scope.tenant(), scope.company());
        long asset = configuration.assetAccountId();
        long fund = configuration.fundAccountId();
        long expense = configuration.expenseAccountId();
        long entryId = post(scope, line.invoiceDate(), CAPITALIZATION, lineId,
                "Capitalizzazione " + line.invoiceNumber() + " riga " + line.lineNumber() + " - " + name,
                asset, sourceAccount, line.cost());

        jdbc.update("""
                INSERT INTO fixed_asset (tenant_id, company_id, invoice_line_id, description, acquisition_cost,
                        in_service_date, useful_life_months, asset_account_id, fund_account_id, expense_account_id,
                        capitalization_entry_id,
                        category_id, depreciation_method,
                        gain_account_id, loss_account_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, scope.tenant(), scope.company(), lineId, name, line.cost(), inService, lifeMonths,
                asset, fund, expense, entryId,
                configuration.id(),
                configuration.depreciationMethod(),
                configuration.gainAccountId(),
                configuration.lossAccountId());
        return jdbc.queryForObject("""
                SELECT id FROM fixed_asset WHERE tenant_id=? AND company_id=? AND invoice_line_id=?
                """, Long.class, scope.tenant(), scope.company(), lineId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long postFirstDepreciation(long assetId) {
        return registerInstallment(assetId, 1);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long postDepreciation(long assetId, int number) {
        return registerInstallment(assetId, number);
    }

    private long registerInstallment(long assetId, int number) {
        Scope scope = scope();
        Asset asset = requireAsset(scope, assetId, true);
        requireActivePlan(asset);
        List<Installment> posted = postedInstallments(scope, assetId);
        for (Installment installment : posted) {
            if (installment.number() == number) {
                return installment.entryId();
            }
        }

        Installment next = nextInstallment(asset, posted);
        if (next == null || next.number() != number) {
            throw new BusinessException("È possibile registrare solo la prossima quota del piano.");
        }
        if (next.date().getYear() > 9999) {
            throw new BusinessException("La data della quota supera l’anno 9999.");
        }
        long entry = post(scope, next.date(), DEPRECIATION, assetId,
                "Quota " + number + " ammortamento cespite " + assetId + " - " + asset.description(),
                asset.expenseAccountId(), asset.fundAccountId(), next.amount());

        // A reversed quota keeps its original journal in the reversal history.
        int updated = jdbc.update("""
                UPDATE fixed_asset_depreciation SET journal_entry_id=?
                WHERE asset_id=? AND installment_no=?
                """, entry, assetId, number);
        if (updated == 0) {
            jdbc.update("""
                    INSERT INTO fixed_asset_depreciation (asset_id, installment_no, journal_entry_id)
                    VALUES (?, ?, ?)
                    """, assetId, number, entry);
        }
        if (number == 1) {
            jdbc.update("""
                    UPDATE fixed_asset SET first_depreciation_entry_id=?
                    WHERE tenant_id=? AND company_id=? AND id=?
                    """, entry, scope.tenant(), scope.company(), assetId);
        }
        return entry;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long reverseLastDepreciation(long assetId, long originalEntryId) {
        Scope scope = scope();
        Asset asset = requireAsset(scope, assetId, true);
        requireActivePlan(asset);
        for (ReversedInstallment previous : reversedInstallments(scope, assetId)) {
            if (previous.original().entryId() == originalEntryId) {
                return previous.reversalEntryId();
            }
        }

        List<Installment> posted = postedInstallments(scope, assetId);
        if (posted.isEmpty() || posted.getLast().entryId() != originalEntryId) {
            throw new BusinessException("È possibile stornare solo l’ultima quota registrata del cespite.");
        }

        Installment original = posted.getLast();
        long reversal = post(scope, original.date(), DEPRECIATION_REVERSAL, originalEntryId,
                "Storno quota " + original.number() + " cespite " + assetId + " - " + original.entryNumber(),
                asset.fundAccountId(), asset.expenseAccountId(), original.amount());
        jdbc.update("""
                INSERT INTO fixed_asset_depreciation_reversal
                    (original_entry_id, reversal_entry_id, asset_id, installment_no)
                VALUES (?, ?, ?, ?)
                """, originalEntryId, reversal, assetId, original.number());
        return reversal;
    }

    @Transactional(readOnly = true)
    public boolean isSaleDisposal(long assetId, long entryId) {
        return isSaleDisposal(scope(), assetId, entryId);
    }

    private boolean isSaleDisposal(Scope scope, long assetId, long entryId) {
        Long n=jdbc.queryForObject("""
                SELECT COUNT(*) FROM fixed_asset_sale
                WHERE tenant_id=? AND company_id=? AND asset_id=? AND sale_entry_id=?
                """, Long.class, scope.tenant(), scope.company(), assetId, entryId);
        return n != null && n > 0;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long disposeWithoutProceeds(long assetId, LocalDate date) {
        Scope scope = scope();
        Asset asset = requireAsset(scope, assetId, true);
        Long activeSales=jdbc.queryForObject("""
                SELECT COUNT(*) FROM fixed_asset_sale
                WHERE tenant_id=? AND company_id=? AND active_asset_id=?
                """, Long.class, scope.tenant(), scope.company(), assetId);
        if(activeSales != null && activeSales > 0)
            throw new BusinessException("Il cespite è ceduto: utilizza la procedura di storno della cessione.");
        if (asset.disposal() != null) {
            if (asset.disposal().date().equals(date)) {
                return asset.disposal().entryId();
            }
            throw new BusinessException("Il cespite risulta già dismesso.");
        }
        List<Installment> posted = postedInstallments(scope, assetId);
        if (date == null || date.getYear() > 9999 || date.isBefore(earliestDisposalDate(asset, posted))) {
            throw new BusinessException("La data di dismissione deve essere pari o successiva all’entrata in funzione e all’ultima quota registrata.");
        }

        BigDecimal fund = asset.fundBalance();
        BigDecimal loss = asset.carryingAmount();
        if (fund.signum() < 0 || loss.signum() < 0) {
            throw new BusinessException("Valori contabili del cespite incoerenti.");
        }
        var lines = new ArrayList<JournalEntryLineForm>(3);
        if (fund.signum() > 0) {
            lines.add(journalLine(asset.fundAccountId(), fund, null));
        }
        if (loss.signum() > 0) {
            // Serialize the setup of the shared loss account for this company.
            jdbc.queryForObject("SELECT id FROM company WHERE tenant_id=? AND id=? FOR UPDATE", Long.class,
                    scope.tenant(), scope.company());
            Long configuredLossAccount = jdbc.queryForObject("""
                    SELECT loss_account_id FROM fixed_asset
                    WHERE tenant_id=? AND company_id=? AND id=?
                    """, Long.class, scope.tenant(), scope.company(), assetId);

            long lossAccount = configuredLossAccount == null
                    ? fixedAccount(scope, DISPOSAL_LOSS_ACCOUNT)
                    : configuredLossAccount;

            lines.add(journalLine(lossAccount, loss, null));
        }
        lines.add(journalLine(asset.assetAccountId(), null, asset.cost()));
        long entry = post(scope, date, DISPOSAL, assetId,
                "Dismissione senza corrispettivo cespite " + assetId + " - " + asset.description(), lines);

        int updated = jdbc.update("""
                UPDATE fixed_asset_disposal SET journal_entry_id=?, loss_amount=? WHERE asset_id=?
                """, entry, loss, assetId);
        if (updated == 0) {
            jdbc.update("""
                    INSERT INTO fixed_asset_disposal (asset_id, journal_entry_id, loss_amount) VALUES (?, ?, ?)
                    """, assetId, entry, loss);
        }
        return entry;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long reverseDisposal(long assetId, long originalEntryId) {
        Scope scope = scope();
        Asset asset = requireAsset(scope, assetId, true);
        if (isSaleDisposal(scope, assetId, originalEntryId)) {
            throw new BusinessException("Per questa scrittura utilizza lo storno dedicato della cessione.");
        }
        for (ReversedDisposal previous : reversedDisposals(scope, assetId)) {
            if (previous.originalEntryId() == originalEntryId) {
                return previous.reversalEntryId();
            }
        }
        Disposal original = asset.disposal();
        if (original == null || original.entryId() != originalEntryId) {
            throw new BusinessException("La dismissione indicata non è attiva per questo cespite.");
        }

        // Reverse the exact journal lines, including any loss account used at disposal.
        var lines = jdbc.query("""
                SELECT l.account_id, l.debit_amount, l.credit_amount
                FROM journal_entry_line l
                JOIN journal_entry j ON j.id=l.journal_entry_id AND j.tenant_id=l.tenant_id AND j.company_id=l.company_id
                WHERE l.tenant_id=? AND l.company_id=? AND j.id=? AND j.causal_code=?
                  AND j.reference_id=? AND j.posted=1 AND j.currency_code='EUR'
                ORDER BY l.line_no
                """, (rs, row) -> journalLine(rs.getLong("account_id"), rs.getBigDecimal("credit_amount"),
                        rs.getBigDecimal("debit_amount")),
                scope.tenant(), scope.company(), originalEntryId, DISPOSAL, assetId);
        if (lines.size() < 2) {
            throw new BusinessException("La scrittura di dismissione non contiene le righe da stornare.");
        }
        long reversal = post(scope, original.date(), DISPOSAL_REVERSAL, originalEntryId,
                "Storno dismissione cespite " + assetId + " - " + original.entryNumber(), lines);

        jdbc.update("""
                INSERT INTO fixed_asset_disposal_reversal (original_entry_id, reversal_entry_id, asset_id)
                VALUES (?, ?, ?)
                """, originalEntryId, reversal, assetId);
        return reversal;
    }

    private List<ReversedDisposal> reversedDisposals(Scope scope, long assetId) {
        return jdbc.query("""
                SELECT j.id, j.entry_number, j.entry_date,
                       reversal_journal.id AS reversal_entry_id, reversal_journal.entry_number AS reversal_number
                FROM fixed_asset_disposal_reversal r
                JOIN journal_entry j ON j.id=r.original_entry_id
                JOIN journal_entry reversal_journal ON reversal_journal.id=r.reversal_entry_id
                     AND reversal_journal.tenant_id=j.tenant_id AND reversal_journal.company_id=j.company_id
                WHERE r.asset_id=? AND j.tenant_id=? AND j.company_id=?
                ORDER BY reversal_journal.id
                """, (rs, row) -> new ReversedDisposal(rs.getLong("id"), rs.getString("entry_number"),
                        rs.getLong("reversal_entry_id"), rs.getString("reversal_number"),
                        rs.getObject("entry_date", LocalDate.class)),
                assetId, scope.tenant(), scope.company());
    }

    private static LocalDate earliestDisposalDate(Asset asset, List<Installment> posted) {
        return posted.isEmpty() ? asset.inServiceDate() : posted.getLast().date();
    }

    private void requireActivePlan(Asset asset) {
        if (asset.disposal() != null) {
            throw new BusinessException("Il piano è chiuso per dismissione del cespite.");
        }
    }

    private List<ReversedInstallment> reversedInstallments(Scope scope, long assetId) {
        return jdbc.query("""
                SELECT r.installment_no, j.entry_date, j.total_debit, j.id, j.entry_number,
                       reversal_journal.id AS reversal_entry_id, reversal_journal.entry_number AS reversal_entry_number
                FROM fixed_asset_depreciation_reversal r
                JOIN journal_entry j ON j.id=r.original_entry_id
                JOIN journal_entry reversal_journal ON reversal_journal.id=r.reversal_entry_id
                     AND reversal_journal.tenant_id=j.tenant_id AND reversal_journal.company_id=j.company_id
                WHERE r.asset_id=? AND j.tenant_id=? AND j.company_id=?
                ORDER BY r.installment_no, j.id
                """, (rs, row) -> new ReversedInstallment(installment(rs), rs.getLong("reversal_entry_id"),
                        rs.getString("reversal_entry_number")),
                assetId, scope.tenant(), scope.company());
    }

    private List<Installment> postedInstallments(Scope scope, long assetId) {
        return jdbc.query("""
                SELECT d.installment_no, j.entry_date, j.total_debit, j.id, j.entry_number
                FROM fixed_asset_depreciation d
                JOIN journal_entry j ON j.id=d.journal_entry_id
                WHERE d.asset_id=? AND j.tenant_id=? AND j.company_id=?
                  AND NOT EXISTS (SELECT 1 FROM fixed_asset_depreciation_reversal r WHERE r.original_entry_id=j.id)
                ORDER BY d.installment_no
                """, (rs, row) -> installment(rs), assetId, scope.tenant(), scope.company());
    }

    private Installment installment(ResultSet rs) throws SQLException {
        return new Installment(rs.getInt("installment_no"), rs.getObject("entry_date", LocalDate.class),
                rs.getBigDecimal("total_debit"), rs.getLong("id"), rs.getString("entry_number"));
    }

    private Installment nextInstallment(Asset asset, List<Installment> posted) {
        int lastNumber = posted.isEmpty() ? 0 : posted.getLast().number();
        BigDecimal remaining = asset.carryingAmount();
        if (remaining.signum() <= 0) {
            return null;
        }
        for (int number = lastNumber + 1; number <= asset.lifeMonths(); number++) {
            BigDecimal amount = number == asset.lifeMonths() ? remaining : asset.installmentAmount(number).min(remaining);
            if (amount.signum() > 0) {
                return new Installment(number, asset.periodEnd(number), amount, null, null);
            }
        }
        return null;
    }

    private long purchaseAccount(Scope scope, long invoiceId) {
        var ids = jdbc.queryForList("""
                SELECT l.account_id
                FROM supplier_invoice i
                JOIN journal_entry j ON j.tenant_id=i.tenant_id AND j.company_id=i.company_id
                     AND j.reference_type='SUPPLIER_INVOICE' AND j.reference_id=i.id
                JOIN journal_entry_line l ON l.journal_entry_id=j.id AND l.tenant_id=j.tenant_id AND l.company_id=j.company_id
                JOIN account a ON a.id=l.account_id AND a.tenant_id=i.tenant_id AND a.company_id=i.company_id
                WHERE i.tenant_id=? AND i.company_id=? AND i.id=?
                  AND j.posted=1 AND j.currency_code='EUR' AND a.code='5100' AND a.account_type='COST'
                  AND l.debit_amount=i.subtotal_amount AND l.credit_amount=0
                """, Long.class, scope.tenant(), scope.company(), invoiceId);
        if (ids.size() != 1) {
            throw new BusinessException("La scrittura della fattura non contiene l’imponibile sul conto 5100.");
        }
        return ids.getFirst();
    }

    private long fixedAccount(Scope scope, AccountSpec spec) {
        var accounts = jdbc.queryForList("""
                SELECT id, name, account_type, nature, active+0 AS active, leaf_account+0 AS leaf
                FROM account WHERE tenant_id=? AND company_id=? AND code=? FOR UPDATE
                """, scope.tenant(), scope.company(), spec.code());
        if (!accounts.isEmpty()) {
            var account = accounts.getFirst();
            if (!spec.name().equals(account.get("name")) || !spec.type().equals(account.get("account_type"))
                    || !spec.nature().equals(account.get("nature"))
                    || ((Number) account.get("active")).intValue() != 1
                    || ((Number) account.get("leaf")).intValue() != 1) {
                throw new BusinessException("Verifica la configurazione del conto " + spec.code() + " " + spec.name() + ".");
            }
            return ((Number) account.get("id")).longValue();
        }
        int created = jdbc.update("""
                INSERT INTO account (tenant_id, company_id, code, name, account_type, nature, parent_id,
                        level_no, leaf_account, system_account, active, created_at, updated_at)
                SELECT tenant_id, company_id, ?, ?, ?, ?, id, level_no+1, 1, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM account WHERE tenant_id=? AND company_id=? AND code=? AND active=1 AND leaf_account=0
                """, spec.code(), spec.name(), spec.type(), spec.nature(), scope.tenant(), scope.company(), spec.parent());
        if (created != 1) {
            throw new BusinessException("Il conto padre " + spec.parent() + " deve essere attivo.");
        }
        return jdbc.queryForObject("SELECT id FROM account WHERE tenant_id=? AND company_id=? AND code=?",
                Long.class, scope.tenant(), scope.company(), spec.code());
    }

    private long post(Scope scope, LocalDate date, String causal, long reference, String description,
                      long debit, long credit, BigDecimal amount) {
        return post(scope, date, causal, reference, description,
                List.of(journalLine(debit, amount, null), journalLine(credit, null, amount)));
    }

    private long post(Scope scope, LocalDate date, String causal, long reference, String description,
                      List<JournalEntryLineForm> lines) {
        var form = new JournalEntryForm();
        form.setEntryDate(date);
        form.setCausalCode(causal);
        form.setCurrencyCode("EUR");
        form.setDescription(description);
        form.setLines(lines);
        return journalEntries.createEntry(scope.tenant(), form, causal, reference);
    }

    private JournalEntryLineForm journalLine(long account, BigDecimal debit, BigDecimal credit) {
        var line = new JournalEntryLineForm();
        line.setAccountId(account);
        line.setDebitAmount(debit);
        line.setCreditAmount(credit);
        return line;
    }

    private Asset requireAsset(Scope scope, long id, boolean lock) {
        if (lock) {
            jdbc.queryForList("SELECT id FROM fixed_asset WHERE tenant_id=? AND company_id=? AND id=? FOR UPDATE",
                    Long.class, scope.tenant(), scope.company(), id);
        }
        return jdbc.query(ASSETS + " AND a.id=?", this::asset, scope.tenant(), scope.company(), id)
                .stream().findFirst().orElseThrow(() -> new BusinessException("Cespite non disponibile nella società selezionata."));
    }

    private Scope scope() {
        return new Scope(tenantContext.getCurrentTenantId(), companyContext.requireCurrentCompanyId());
    }

    private InvoiceLine invoiceLine(ResultSet rs, int row) throws SQLException {
        return new InvoiceLine(rs.getLong("invoice_id"), rs.getString("invoice_number"),
                rs.getObject("invoice_date", LocalDate.class), rs.getLong("line_id"), rs.getInt("line_no"),
                rs.getString("description"), rs.getBigDecimal("line_subtotal"), rs.getObject("asset_id", Long.class));
    }

    private Asset asset(ResultSet rs, int row) throws SQLException {
        Long disposalEntry = rs.getObject("disposal_entry_id", Long.class);
        Disposal disposal = disposalEntry == null ? null : new Disposal(disposalEntry, rs.getString("disposal_number"),
                rs.getObject("disposal_date", LocalDate.class), rs.getBigDecimal("loss_amount"));
        return new Asset(rs.getLong("id"), rs.getObject("invoice_id", Long.class), rs.getString("invoice_number"), rs.getObject("line_no", Integer.class),
                rs.getString("origin_type"), rs.getObject("origin_date", java.time.LocalDate.class), rs.getString("origin_document"), rs.getString("origin_reason"),
                rs.getString("description"), rs.getBigDecimal("acquisition_cost"), rs.getObject("in_service_date", LocalDate.class),
                rs.getInt("useful_life_months"), rs.getLong("asset_account_id"), rs.getLong("fund_account_id"),
                rs.getLong("expense_account_id"), rs.getLong("capitalization_entry_id"),
                rs.getString("capitalization_number"), rs.getBigDecimal("accumulated"), disposal);
    }
}
