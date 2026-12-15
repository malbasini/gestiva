package com.gestiva.accounting.v2.journal.service;

import com.gestiva.accounting.v2.account.entity.Account;
import com.gestiva.accounting.v2.account.repository.AccountRepository;
import com.gestiva.accounting.v2.journal.entity.JournalEntry;
import com.gestiva.accounting.v2.journal.entity.JournalEntryLine;
import com.gestiva.accounting.v2.journal.repository.JournalEntryLineRepository;
import com.gestiva.accounting.v2.journal.repository.JournalEntryRepository;
import com.gestiva.billing.invoice.entity.Invoice;
import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.purchasing.invoice.repository.SupplierInvoiceRepository;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.accounting.v2.period.AccountingPeriodService;
import com.gestiva.settings.sequence.service.DocumentSequenceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import com.gestiva.security.company.context.CompanyContext;

@Service
@Transactional
public class JournalAutoPostingService {

    private final JournalEntryRepository journalEntryRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final AccountRepository accountRepository;
    private final DocumentSequenceService documentSequenceService;
    private final InvoiceRepository invoiceRepository;
    private final SupplierInvoiceRepository supplierInvoiceRepository;
    private final CompanyContext companyContext;
    private final AccountingPeriodService accountingPeriods;

    public JournalAutoPostingService(JournalEntryRepository journalEntryRepository,
                                     JournalEntryLineRepository journalEntryLineRepository,
                                     AccountRepository accountRepository,
                                     DocumentSequenceService documentSequenceService,
                                     InvoiceRepository invoiceRepository,
                                     SupplierInvoiceRepository supplierInvoiceRepository,
                                     CompanyContext companyContext, AccountingPeriodService accountingPeriods) {

        this.journalEntryRepository = journalEntryRepository;
        this.journalEntryLineRepository = journalEntryLineRepository;
        this.accountRepository = accountRepository;
        this.documentSequenceService = documentSequenceService;
        this.invoiceRepository = invoiceRepository;
        this.supplierInvoiceRepository = supplierInvoiceRepository;
        this.companyContext = companyContext;
        this.accountingPeriods = accountingPeriods;
    }

    public Long postCustomerReceipt(Long tenantId,
                                    LocalDate entryDate,
                                    String documentNumber,
                                    BigDecimal amount,
                                    String currencyCode,
                                    Long paymentDueId,
                                    String notes) {

        Long companyId = requireCompanyId();
        BigDecimal value = scale(amount);
        Account bank = requireAccount(tenantId, companyId,"1120");
        Account customerReceivables = requireAccount(tenantId, companyId,"1210");

        JournalEntry entry = new JournalEntry();
        entry.setTenantId(tenantId);
        entry.setCompanyId(companyId);
        accountingPeriods.requireOpen(tenantId, companyId, entryDate);
        entry.setEntryNumber(nextEntryNumber(tenantId, companyId));
        entry.setEntryDate(entryDate);
        entry.setCausalCode("CUSTOMER_RECEIPT");
        entry.setDescription("Incasso cliente su scadenza " + documentNumber);
        entry.setReferenceType("PAYMENT_DUE");
        entry.setReferenceId(paymentDueId);
        entry.setCurrencyCode(currencyCode);
        entry.setTotalDebit(value);
        entry.setTotalCredit(value);
        entry.setPosted(true);
        entry.setNotes(notes);

        JournalEntry saved = journalEntryRepository.save(entry);

        JournalEntryLine line1 = new JournalEntryLine();
        line1.setTenantId(tenantId);
        line1.setCompanyId(companyId);
        line1.setJournalEntryId(saved.getId());
        line1.setLineNo(1);
        line1.setAccountId(bank.getId());
        line1.setDescription("Incasso su banca");
        line1.setDebitAmount(value);
        line1.setCreditAmount(zero());

        JournalEntryLine line2 = new JournalEntryLine();
        line2.setTenantId(tenantId);
        line2.setCompanyId(companyId);
        line2.setJournalEntryId(saved.getId());
        line2.setLineNo(2);
        line2.setAccountId(customerReceivables.getId());
        line2.setDescription("Chiusura credito cliente");
        line2.setDebitAmount(zero());
        line2.setCreditAmount(value);

        journalEntryLineRepository.save(line1);
        journalEntryLineRepository.save(line2);

        return saved.getId();
    }

    public Long postSupplierPayment(Long tenantId,
                                    LocalDate entryDate,
                                    String documentNumber,
                                    BigDecimal amount,
                                    String currencyCode,
                                    Long paymentDueId,
                                    String notes) {

        Long companyId = requireCompanyId();
        BigDecimal value = scale(amount);

        Account bank = requireAccount(tenantId, companyId,"1120");
        Account supplierPayables = requireAccount(tenantId, companyId,"2110");

        JournalEntry entry = new JournalEntry();
        entry.setTenantId(tenantId);
        entry.setCompanyId(companyId);
        accountingPeriods.requireOpen(tenantId, companyId, entryDate);
        entry.setEntryNumber(nextEntryNumber(tenantId, companyId));
        entry.setEntryDate(entryDate);
        entry.setCausalCode("SUPPLIER_PAYMENT");
        entry.setDescription("Pagamento fornitore su scadenza " + documentNumber);
        entry.setReferenceType("PAYMENT_DUE");
        entry.setReferenceId(paymentDueId);
        entry.setCurrencyCode(currencyCode);
        entry.setTotalDebit(value);
        entry.setTotalCredit(value);
        entry.setPosted(true);
        entry.setNotes(notes);

        JournalEntry saved = journalEntryRepository.save(entry);

        JournalEntryLine line1 = new JournalEntryLine();
        line1.setTenantId(tenantId);
        line1.setCompanyId(companyId);
        line1.setJournalEntryId(saved.getId());
        line1.setLineNo(1);
        line1.setAccountId(supplierPayables.getId());
        line1.setDescription("Chiusura debito fornitore");
        line1.setDebitAmount(value);
        line1.setCreditAmount(zero());

        JournalEntryLine line2 = new JournalEntryLine();
        line2.setTenantId(tenantId);
        line2.setCompanyId(companyId);
        line2.setJournalEntryId(saved.getId());
        line2.setLineNo(2);
        line2.setAccountId(bank.getId());
        line2.setDescription("Pagamento da banca");
        line2.setDebitAmount(zero());
        line2.setCreditAmount(value);

        journalEntryLineRepository.save(line1);
        journalEntryLineRepository.save(line2);

        return saved.getId();
    }

    private Long requireCompanyId() {
        Long companyId = companyContext.resolveCurrentCompanyId();
        if (companyId == null) {
            throw new BusinessException(
                    "Nessuna società attiva selezionata."
            );
        }
        return companyId;
    }

    private Account requireAccount(Long tenantId, Long companyId, String code) {

        Account account = accountRepository
                .findByTenantIdAndCompanyIdAndCode(tenantId, companyId, code)
                .orElseThrow(() -> new BusinessException(
                        "Conto contabile non trovato nella società attiva: " + code
                ));
        if (!account.isActive()) {
            throw new BusinessException(
                    "Il conto contabile " + code + " è disattivato."
            );
        }
        if (!account.isLeafAccount()) {
            throw new BusinessException(
                    "Il conto contabile " + code + " non è movimentabile."
            );
        }
        return account;
    }
    private String nextEntryNumber(Long tenantId, Long companyId) {
        return documentSequenceService.nextJournalEntryNumber(
                tenantId,
                companyId
        );
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null
                ? zero()
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public void postCustomerInvoice(Long tenantId,
                                    LocalDate entryDate,
                                    String documentNumber,
                                    BigDecimal taxableAmount,
                                    BigDecimal taxAmount,
                                    BigDecimal totalAmount,
                                    String currencyCode,
                                    Long invoiceId,
                                    String notes) {

        Long companyId = requireCompanyId();
        BigDecimal imponibile = scale(taxableAmount);
        BigDecimal iva = scale(taxAmount);
        BigDecimal totale = scale(totalAmount);

        Account customerReceivables = requireAccount(tenantId, companyId,"1210");
        Account salesRevenue = requireAccount(tenantId, companyId,"4100");
        Account vatOutput = requireAccount(tenantId, companyId,"2210");

        JournalEntry entry = new JournalEntry();
        entry.setTenantId(tenantId);
        entry.setCompanyId(companyId);
        accountingPeriods.requireOpen(tenantId, companyId, entryDate);
        entry.setEntryNumber(nextEntryNumber(tenantId, companyId));
        entry.setEntryDate(entryDate);
        entry.setCausalCode("SALES_INVOICE");
        entry.setDescription("Fattura cliente " + documentNumber);
        entry.setReferenceType("CUSTOMER_INVOICE");
        entry.setReferenceId(invoiceId);
        entry.setCurrencyCode(currencyCode);
        entry.setTotalDebit(totale);
        entry.setTotalCredit(totale);
        entry.setPosted(true);
        entry.setNotes(notes);

        JournalEntry saved = journalEntryRepository.save(entry);

        JournalEntryLine line1 = new JournalEntryLine();
        line1.setTenantId(tenantId);
        line1.setCompanyId(companyId);
        line1.setJournalEntryId(saved.getId());
        line1.setLineNo(1);
        line1.setAccountId(customerReceivables.getId());
        line1.setDescription("Rilevazione credito cliente");
        line1.setDebitAmount(totale);
        line1.setCreditAmount(zero());

        JournalEntryLine line2 = new JournalEntryLine();
        line2.setTenantId(tenantId);
        line2.setCompanyId(companyId);
        line2.setJournalEntryId(saved.getId());
        line2.setLineNo(2);
        line2.setAccountId(salesRevenue.getId());
        line2.setDescription("Ricavi da vendite");
        line2.setDebitAmount(zero());
        line2.setCreditAmount(imponibile);

        JournalEntryLine line3 = new JournalEntryLine();
        line3.setTenantId(tenantId);
        line3.setCompanyId(companyId);
        line3.setJournalEntryId(saved.getId());
        line3.setLineNo(3);
        line3.setAccountId(vatOutput.getId());
        line3.setDescription("IVA a debito");
        line3.setDebitAmount(zero());
        line3.setCreditAmount(iva);
        Invoice invoice = invoiceRepository
                .findByTenantIdAndCompanyIdAndId(tenantId, companyId, invoiceId)
                .orElseThrow(() -> new BusinessException(
                        "Fattura non trovata nella società attiva."
                ));
        if (invoice != null) {
            invoice.setStatus("ISSUED");
            invoiceRepository.save(invoice);
        }
        journalEntryLineRepository.save(line1);
        journalEntryLineRepository.save(line2);
        journalEntryLineRepository.save(line3);

    }

    public Long postSupplierInvoice(Long tenantId,
                                    LocalDate entryDate,
                                    String documentNumber,
                                    BigDecimal taxableAmount,
                                    BigDecimal taxAmount,
                                    BigDecimal totalAmount,
                                    String currencyCode,
                                    Long supplierInvoiceId,
                                    String notes) {

        Long companyId = requireCompanyId();

        if (supplierInvoiceId == null) {
            throw new BusinessException(
                    "Identificativo della fattura fornitore mancante."
            );
        }

        var supplierInvoice = supplierInvoiceRepository
                .findByTenantIdAndCompanyIdAndId(
                        tenantId,
                        companyId,
                        supplierInvoiceId
                )
                .orElseThrow(() -> new BusinessException(
                        "Fattura fornitore non trovata nella società corrente."
                ));

        // Gestiva V2 - Contabilizzazione consentita solo
        // per fatture fornitori registrate.
        if (!"REGISTERED".equals(supplierInvoice.getStatus())) {
            throw new BusinessException(
                    "Contabilizzazione fattura fornitore non consentita: "
                            + "stato diverso da REGISTERED."
            );
        }


        if (!java.util.Objects.equals(
                    supplierInvoice.getInvoiceNumber(), documentNumber)
                || !java.util.Objects.equals(
                    supplierInvoice.getInvoiceDate(), entryDate)
                || !java.util.Objects.equals(
                    supplierInvoice.getCurrencyCode(), currencyCode)) {
            throw new BusinessException(
                    "Dati documentali non coerenti con la fattura fornitore."
            );
        }

        if (taxableAmount == null
                || taxAmount == null
                || totalAmount == null
                || supplierInvoice.getSubtotalAmount() == null
                || supplierInvoice.getTaxAmount() == null
                || supplierInvoice.getTotalAmount() == null) {
            throw new BusinessException(
                    "Importi della fattura fornitore non disponibili."
            );
        }

        if (taxableAmount.compareTo(
                    supplierInvoice.getSubtotalAmount()) != 0
                || taxAmount.compareTo(
                    supplierInvoice.getTaxAmount()) != 0
                || totalAmount.compareTo(
                    supplierInvoice.getTotalAmount()) != 0) {
            throw new BusinessException(
                    "Importi contabili non coerenti con la fattura fornitore."
            );
        }

        if (journalEntryRepository
                .existsByTenantIdAndCompanyIdAndReferenceTypeAndReferenceId(
                        tenantId,
                        companyId,
                        "SUPPLIER_INVOICE",
                        supplierInvoiceId
                )) {
            throw new BusinessException(
                    "La fattura fornitore è già stata contabilizzata."
            );
        }

        if (taxableAmount == null || taxAmount == null || totalAmount == null) {
            throw new BusinessException(
                    "Gli importi della fattura fornitore non possono essere nulli."
            );
        }

        BigDecimal imponibile = scale(taxableAmount);
        BigDecimal iva = scale(taxAmount);
        BigDecimal totale = scale(totalAmount);

        if (imponibile.signum() < 0 || iva.signum() < 0 || totale.signum() <= 0) {
            throw new BusinessException(
                    "Gli importi della fattura fornitore non sono validi."
            );
        }

        if (imponibile.add(iva).compareTo(totale) != 0) {
            throw new BusinessException(
                    "La fattura fornitore non è quadrata: "
                            + "imponibile + IVA deve essere uguale al totale."
            );
        }

        Account purchaseCosts = requireAccount(tenantId,companyId, "5100");
        Account vatInput = requireAccount(tenantId, companyId,"2220");
        Account supplierPayables = requireAccount(tenantId,companyId, "2110");

        JournalEntry entry = new JournalEntry();
        entry.setTenantId(tenantId);
        entry.setCompanyId(companyId);
        accountingPeriods.requireOpen(tenantId, companyId, entryDate);
        entry.setEntryNumber(nextEntryNumber(tenantId, companyId));
        entry.setEntryDate(entryDate);
        entry.setCausalCode("PURCHASE_INVOICE");
        entry.setDescription("Fattura fornitore " + documentNumber);
        entry.setReferenceType("SUPPLIER_INVOICE");
        entry.setReferenceId(supplierInvoiceId);
        entry.setCurrencyCode(currencyCode);
        entry.setTotalDebit(totale);
        entry.setTotalCredit(totale);
        entry.setPosted(true);
        entry.setNotes(notes);

        JournalEntry saved = journalEntryRepository.save(entry);

        JournalEntryLine line1 = new JournalEntryLine();
        line1.setTenantId(tenantId);
        line1.setCompanyId(companyId);
        line1.setJournalEntryId(saved.getId());
        line1.setLineNo(1);
        line1.setAccountId(purchaseCosts.getId());
        line1.setDescription("Rilevazione costo acquisto");
        line1.setDebitAmount(imponibile);
        line1.setCreditAmount(zero());

        JournalEntryLine line2 = new JournalEntryLine();
        line2.setTenantId(tenantId);
        line2.setCompanyId(companyId);
        line2.setJournalEntryId(saved.getId());
        line2.setLineNo(2);
        line2.setAccountId(vatInput.getId());
        line2.setDescription("IVA a credito");
        line2.setDebitAmount(iva);
        line2.setCreditAmount(zero());

        JournalEntryLine line3 = new JournalEntryLine();
        line3.setTenantId(tenantId);
        line3.setCompanyId(companyId);
        line3.setJournalEntryId(saved.getId());
        line3.setLineNo(3);
        line3.setAccountId(supplierPayables.getId());
        line3.setDescription("Rilevazione debito fornitore");
        line3.setDebitAmount(zero());
        line3.setCreditAmount(totale);

        journalEntryLineRepository.save(line1);
        journalEntryLineRepository.save(line2);
        journalEntryLineRepository.save(line3);

        return saved.getId();
    }
}