package com.gestiva.accounting.v2.asset;

import com.gestiva.accounting.v2.journal.service.JournalEntryService;
import com.gestiva.accounting.v2.journal.web.JournalEntryForm;
import com.gestiva.accounting.v2.journal.web.JournalEntryLineForm;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class FixedAssetAcquisitionService {

    private static final String ORIGIN = "DIRECT_ACQUISITION";

    private static final String CAUSAL =
            "FIXED_ASSET_DIRECT";

    private static final String CURRENCY = "EUR";

    private static final Pattern OPERATION_KEY =
            Pattern.compile("[A-Za-z0-9._:-]{1,64}");

    private static final BigDecimal MAX_COST =
            new BigDecimal("9999999999999.99");

    public record AcquisitionCommand(
            String operationKey,
            long categoryId,
            String description,
            BigDecimal acquisitionCost,
            LocalDate acquisitionDate,
            LocalDate inServiceDate,
            Integer usefulLifeMonths,
            long counterpartAccountId,
            String documentReference,
            String reason) {
    }

    public record AcquisitionResult(
            long assetId,
            long journalEntryId,
            boolean replayed) {
    }

    private record Scope(
            long tenantId,
            long companyId) {
    }

    private record ExistingAcquisition(
            long assetId,
            Long journalEntryId,
            String originType,
            byte[] fingerprint) {
    }

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;
    private final FixedAssetCategoryService categories;
    private final FixedAssetCounterpartPolicyService policies;
    private final JournalEntryService journalEntries;

    public FixedAssetAcquisitionService(
            JdbcTemplate jdbc,
            TenantContext tenantContext,
            CompanyContext companyContext,
            FixedAssetCategoryService categories,
            FixedAssetCounterpartPolicyService policies,
            JournalEntryService journalEntries) {

        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
        this.categories = categories;
        this.policies = policies;
        this.journalEntries = journalEntries;
    }

    @Transactional(
            isolation = Isolation.READ_COMMITTED,
            rollbackFor = Exception.class)
    public AcquisitionResult acquire(AcquisitionCommand input) {

        requireAccountingOperator();

        Scope scope = scope();

        AcquisitionCommand command = normalize(input);

        byte[] fingerprint = fingerprint(scope, command);

        lockCompany(scope);

        ExistingAcquisition existing = findExisting(
                scope, command.operationKey());

        if (existing != null) {
            return replay(existing, fingerprint);
        }

        FixedAssetCategoryService.Category category =
                categories.requireForCapitalization(
                        command.categoryId());

        int life = command.usefulLifeMonths() == null
                ? category.defaultUsefulLifeMonths()
                : command.usefulLifeMonths();

        validatePlan(command, category, life);

        long counterpart = command.counterpartAccountId();

        if (counterpart == category.assetAccountId()
                || counterpart == category.fundAccountId()
                || counterpart == category.expenseAccountId()
                || counterpart == category.gainAccountId()
                || counterpart == category.lossAccountId()) {

            throw new BusinessException(
                    "La contropartita deve essere distinta "
                    + "dai cinque conti della categoria cespite.");
        }

        policies.requireAllowedForPosting(
                FixedAssetCounterpartPolicyService.Purpose
                        .DIRECT_ACQUISITION,
                command.counterpartAccountId());

        long journalEntryId = post(
                scope, command, category);

        long assetId = insertAsset(
                scope, command, category, life,
                journalEntryId);

        insertOrigin(
                scope, command, assetId, fingerprint);

        return new AcquisitionResult(
                assetId, journalEntryId, false);
    }

    private void requireAccountingOperator() {

        var user = tenantContext.getCurrentUserOrNull();

        if (user == null
                || user.getUserId() == null
                || user.getUserId() <= 0
                || user.getAuthorities().stream().noneMatch(
                        authority ->
                                "ROLE_ADMIN".equals(
                                        authority.getAuthority())
                                || "ROLE_ACCOUNTING".equals(
                                        authority.getAuthority()))) {

            throw new AccessDeniedException(
                    "Operazione riservata agli operatori contabili.");
        }
    }

    private Scope scope() {

        Long tenantId = tenantContext.getCurrentTenantId();
        Long companyId = companyContext.requireCurrentCompanyId();

        if (tenantId == null || tenantId <= 0
                || companyId == null || companyId <= 0) {

            throw new AccessDeniedException(
                    "Contesto aziendale non valido.");
        }

        return new Scope(tenantId, companyId);
    }

    private void lockCompany(Scope scope) {

        List<Long> matches = jdbc.query("""
                SELECT id
                FROM company
                WHERE tenant_id = ?
                  AND id = ?
                FOR UPDATE
                """,
                (rs, rowNum) -> rs.getLong("id"),
                scope.tenantId(),
                scope.companyId());

        if (matches.size() != 1) {
            throw new AccessDeniedException(
                    "Società non disponibile.");
        }
    }

    private ExistingAcquisition findExisting(
            Scope scope, String operationKey) {

        List<ExistingAcquisition> matches = jdbc.query("""
                SELECT o.asset_id,
                       o.request_fingerprint,
                       a.capitalization_entry_id,
                       a.origin_type
                FROM fixed_asset_origin o
                JOIN fixed_asset a
                  ON a.tenant_id = o.tenant_id
                 AND a.company_id = o.company_id
                 AND a.id = o.asset_id
                WHERE o.tenant_id = ?
                  AND o.company_id = ?
                  AND o.operation_key = ?
                """,
                (rs, rowNum) -> new ExistingAcquisition(
                        rs.getLong("asset_id"),
                        rs.getObject(
                                "capitalization_entry_id",
                                Long.class),
                        rs.getString("origin_type"),
                        rs.getBytes("request_fingerprint")),
                scope.tenantId(),
                scope.companyId(),
                operationKey);

        if (matches.size() > 1) {
            throw new IllegalStateException(
                    "Chiave operazione duplicata.");
        }

        return matches.isEmpty() ? null : matches.get(0);
    }

    private static AcquisitionResult replay(
            ExistingAcquisition existing,
            byte[] fingerprint) {

        if (!ORIGIN.equals(existing.originType())
                || existing.fingerprint() == null
                || !MessageDigest.isEqual(
                        existing.fingerprint(), fingerprint)) {

            throw new BusinessException(
                    "La chiave operazione è già associata "
                    + "a una richiesta differente.");
        }

        if (existing.assetId() <= 0
                || existing.journalEntryId() == null
                || existing.journalEntryId() <= 0) {

            throw new IllegalStateException(
                    "Acquisizione esistente incompleta.");
        }

        return new AcquisitionResult(
                existing.assetId(),
                existing.journalEntryId(),
                true);
    }

    private long post(
            Scope scope,
            AcquisitionCommand command,
            FixedAssetCategoryService.Category category) {

        JournalEntryForm form = new JournalEntryForm();

        form.setEntryDate(command.acquisitionDate());
        form.setCausalCode(CAUSAL);
        form.setCurrencyCode(CURRENCY);

        form.setDescription(
                "Acquisizione cespite - "
                + command.description());

        form.setNotes(
                "Documento: " + command.documentReference()
                + " | Motivazione: " + command.reason());

        form.setLines(List.of(
                line(category.assetAccountId(),
                        command.acquisitionCost(), null),
                line(command.counterpartAccountId(),
                        null, command.acquisitionCost())));

        Long entryId = journalEntries.createEntry(
                scope.tenantId(),
                form,
                CAUSAL,
                null);

        if (entryId == null || entryId <= 0) {
            throw new IllegalStateException(
                    "Registrazione contabile non generata.");
        }

        return entryId;
    }

    private static JournalEntryLineForm line(
            long accountId,
            BigDecimal debit,
            BigDecimal credit) {

        JournalEntryLineForm line =
                new JournalEntryLineForm();

        line.setAccountId(accountId);
        line.setDebitAmount(debit);
        line.setCreditAmount(credit);

        return line;
    }

    private long insertAsset(
            Scope scope,
            AcquisitionCommand command,
            FixedAssetCategoryService.Category category,
            int life,
            long journalEntryId) {

        GeneratedKeyHolder keys = new GeneratedKeyHolder();

        int inserted = jdbc.update(connection -> {

            PreparedStatement statement =
                    connection.prepareStatement("""
                            INSERT INTO fixed_asset (
                                tenant_id,
                                company_id,
                                invoice_line_id,
                                description,
                                acquisition_cost,
                                in_service_date,
                                useful_life_months,
                                asset_account_id,
                                fund_account_id,
                                expense_account_id,
                                capitalization_entry_id,
                                category_id,
                                depreciation_method,
                                gain_account_id,
                                loss_account_id,
                                origin_type
                            )
                            VALUES (
                                ?, ?, NULL, ?, ?, ?, ?, ?,
                                ?, ?, ?, ?, ?, ?, ?, ?
                            )
                            """,
                            Statement.RETURN_GENERATED_KEYS);

            statement.setLong(1, scope.tenantId());
            statement.setLong(2, scope.companyId());
            statement.setString(3, command.description());
            statement.setBigDecimal(4, command.acquisitionCost());

            statement.setObject(5, command.inServiceDate());
            statement.setInt(6, life);

            statement.setLong(7, category.assetAccountId());
            statement.setLong(8, category.fundAccountId());
            statement.setLong(9, category.expenseAccountId());

            statement.setLong(10, journalEntryId);
            statement.setLong(11, category.id());

            statement.setString(
                    12, category.depreciationMethod());

            statement.setLong(13, category.gainAccountId());
            statement.setLong(14, category.lossAccountId());
            statement.setString(15, ORIGIN);

            return statement;

        }, keys);

        Number generated = keys.getKey();

        if (inserted != 1 || generated == null
                || generated.longValue() <= 0) {

            throw new IllegalStateException(
                    "Identificativo cespite non generato.");
        }

        return generated.longValue();
    }

    private void insertOrigin(
            Scope scope,
            AcquisitionCommand command,
            long assetId,
            byte[] fingerprint) {

        int inserted = jdbc.update("""
                INSERT INTO fixed_asset_origin (
                    asset_id,
                    tenant_id,
                    company_id,
                    operation_key,
                    request_fingerprint,
                    acquisition_date,
                    document_reference,
                    reason,
                    counterpart_account_id
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                assetId,
                scope.tenantId(),
                scope.companyId(),
                command.operationKey(),
                fingerprint,
                command.acquisitionDate(),
                command.documentReference(),
                command.reason(),
                command.counterpartAccountId());

        if (inserted != 1) {
            throw new IllegalStateException(
                    "Origine del cespite non registrata.");
        }
    }

    private static AcquisitionCommand normalize(
            AcquisitionCommand command) {

        if (command == null) {
            throw new BusinessException(
                    "Dati di acquisizione mancanti.");
        }

        String key = command.operationKey();

        if (key == null
                || !OPERATION_KEY.matcher(key).matches()) {

            throw new BusinessException(
                    "Chiave operazione non valida.");
        }

        if (command.categoryId() <= 0) {
            throw new BusinessException(
                    "Seleziona una categoria cespite.");
        }

        if (command.counterpartAccountId() <= 0) {
            throw new BusinessException(
                    "Seleziona una contropartita.");
        }

        String description = requiredText(
                command.description(), 180, "descrizione");

        String documentReference = requiredText(
                command.documentReference(), 180,
                "riferimento documentale");

        String reason = requiredText(
                command.reason(), 500, "motivazione");

        BigDecimal cost = command.acquisitionCost();

        if (cost == null || cost.signum() <= 0
                || cost.compareTo(MAX_COST) > 0) {

            throw new BusinessException(
                    "Costo di acquisizione non valido.");
        }

        try {
            cost = cost.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new BusinessException(
                    "Il costo può contenere al massimo "
                    + "due decimali significativi.");
        }

        LocalDate acquisition = command.acquisitionDate();
        LocalDate inService = command.inServiceDate();

        if (!validDate(acquisition)
                || !validDate(inService)
                || inService.isBefore(acquisition)) {

            throw new BusinessException(
                    "Verifica la data di acquisizione e "
                    + "la data di entrata in funzione.");
        }

        Integer life = command.usefulLifeMonths();

        if (life != null && (life < 1 || life > 600)) {
            throw new BusinessException(
                    "La vita utile deve essere compresa "
                    + "tra 1 e 600 mesi.");
        }

        return new AcquisitionCommand(
                key,
                command.categoryId(),
                description,
                cost,
                acquisition,
                inService,
                life,
                command.counterpartAccountId(),
                documentReference,
                reason);
    }

    private static String requiredText(
            String value, int maximum, String label) {

        String cleaned = value == null ? "" : value.strip();

        if (cleaned.isBlank()
                || cleaned.length() > maximum
                || cleaned.indexOf('\0') >= 0) {

            throw new BusinessException(
                    "Verifica il campo " + label
                    + " (massimo " + maximum + " caratteri).");
        }

        return cleaned;
    }

    private static boolean validDate(LocalDate date) {
        return date != null
                && date.getYear() >= 1000
                && date.getYear() <= 9999;
    }

    private static void validatePlan(
            AcquisitionCommand command,
            FixedAssetCategoryService.Category category,
            int life) {

        if (life < 1 || life > 600) {
            throw new BusinessException(
                    "Vita utile della categoria non valida.");
        }

        if (!"STRAIGHT_LINE".equals(
                category.depreciationMethod())) {

            throw new BusinessException(
                    "Metodo di ammortamento non supportato.");
        }

        if (command.inServiceDate()
                .plusMonths(life - 1L).getYear() > 9999
                || command.acquisitionCost().compareTo(
                        BigDecimal.valueOf(life, 2)) < 0) {

            throw new BusinessException(
                    "Il piano deve terminare entro l’anno "
                    + "9999 e ogni quota deve valere "
                    + "almeno un centesimo.");
        }
    }

    private static byte[] fingerprint(
            Scope scope, AcquisitionCommand command) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            add(digest, "GESTIVA-FA-DIRECT-V1");
            add(digest, ORIGIN);
            add(digest, CURRENCY);
            add(digest, Long.toString(scope.tenantId()));
            add(digest, Long.toString(scope.companyId()));
            add(digest, Long.toString(command.categoryId()));
            add(digest, command.description());

            add(digest,
                    command.acquisitionCost().toPlainString());

            add(digest, command.acquisitionDate().toString());
            add(digest, command.inServiceDate().toString());

            add(digest, command.usefulLifeMonths() == null
                    ? "CATEGORY_DEFAULT"
                    : command.usefulLifeMonths().toString());

            add(digest,
                    Long.toString(command.counterpartAccountId()));

            add(digest, command.documentReference());
            add(digest, command.reason());

            return digest.digest();

        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(
                    "SHA-256 non disponibile.", ex);
        }
    }

    private static void add(
            MessageDigest digest, String value) {

        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

        digest.update(
                ByteBuffer.allocate(Integer.BYTES)
                        .putInt(bytes.length)
                        .array());

        digest.update(bytes);
    }
}
