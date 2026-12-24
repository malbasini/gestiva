package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.period.AccountingPeriodService;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePostingPlan.Accounts;
import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePostingPlan.Line;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.sql.Connection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Locked preflight for a full dedicated reversal. Never writes documents. */
@Service
public class FixedAssetSaleReversalPreparationService {
    private final JdbcTemplate jdbc;
    private final TenantContext tenant;
    private final CompanyContext company;
    private final AccountingPeriodService periods;
    public FixedAssetSaleReversalPreparationService(JdbcTemplate jdbc,TenantContext tenant,CompanyContext company,
            AccountingPeriodService periods) {
        this.jdbc=jdbc; this.tenant=tenant; this.company=company; this.periods=periods;
    }
    public sealed interface Outcome permits Prepared, Replay {}
    public record Replay(long saleId,long creditNoteId,long creditEntryId,long reversalEntryId) implements Outcome {}
    public record Prepared(long tenantId,long companyId,FixedAssetSaleReversalRequest request,
            long assetId,long invoiceId,long invoiceLineId,long customerId,long dueId,long originalSaleEntryId,
            String invoiceNumber,String lineDescription,FixedAssetSaleReversalPlan.Plan plan) implements Outcome {}
    private record Sale(long asset,long invoice,long invoiceLine,long invoiceEntry,long saleEntry,
            String operationKey,byte[] fingerprint,LocalDate date,String reason,
            FixedAssetSaleAmounts.Result amounts,Accounts accounts,Long creditNote,Long creditEntry,
            Long reversalEntry,LocalDate reversalDate,String reversalReason,Long activeAsset) {}
    private record Invoice(long customer,String number) {}
    private record Due(long id,String status,BigDecimal gross,BigDecimal paid,BigDecimal compensated,BigDecimal open) {}

    static void requireTransaction() {
        if(!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                || !Integer.valueOf(Connection.TRANSACTION_READ_COMMITTED)
                     .equals(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel()))
            throw new BusinessException("Lo storno richiede una transazione scrivibile READ COMMITTED.");
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public Outcome prepare(FixedAssetSaleReversalRequest r) {
        requireTransaction();
        if(r==null)throw new BusinessException("Dati storno obbligatori.");
        Long t=tenant.getCurrentTenantId(), c=company.requireCurrentCompanyId();
        if(t==null || t<=0 || c==null || c<=0)throw new BusinessException("Società non disponibile.");
        // Locate within authenticated scope, then use the same lock order as sale/disposal.
        long asset=one(jdbc.queryForList("SELECT asset_id FROM fixed_asset_sale WHERE tenant_id=? AND company_id=? AND id=?",
                Long.class,t,c,r.saleId()),"Cessione non disponibile.");
        one(jdbc.queryForList("SELECT id FROM fixed_asset WHERE tenant_id=? AND company_id=? AND id=? FOR UPDATE",
                Long.class,t,c,asset),"Cespite non disponibile.");
        one(jdbc.queryForList("SELECT id FROM company WHERE tenant_id=? AND id=? FOR UPDATE",
                Long.class,t,c),"Società non disponibile.");
        Sale s=one(jdbc.query("""
                SELECT * FROM fixed_asset_sale WHERE tenant_id=? AND company_id=? AND id=? AND asset_id=? FOR UPDATE
                """,(rs,n)->{
            BigDecimal fund=rs.getBigDecimal("accumulated_depreciation"),net=rs.getBigDecimal("proceeds_net"),
                    loss=rs.getBigDecimal("loss_amount");
            return new Sale(rs.getLong("asset_id"),rs.getLong("invoice_id"),rs.getLong("invoice_line_id"),
                    rs.getLong("invoice_entry_id"),rs.getLong("sale_entry_id"),rs.getString("operation_key"),
                    rs.getBytes("request_fingerprint"),rs.getObject("sale_date",LocalDate.class),rs.getString("reason"),
                    new FixedAssetSaleAmounts.Result(rs.getBigDecimal("historical_cost"),fund,
                            rs.getBigDecimal("carrying_amount"),net,rs.getBigDecimal("tax_pct"),
                            rs.getBigDecimal("tax_amount"),rs.getBigDecimal("invoice_total"),rs.getBigDecimal("gain_amount"),
                            loss,fund.add(net).add(loss)),
                    new Accounts(rs.getLong("asset_account_id"),rs.getLong("fund_account_id"),
                            rs.getLong("gain_account_id"),rs.getLong("loss_account_id"),rs.getLong("revenue_account_id"),
                            rs.getLong("receivable_account_id"),rs.getLong("vat_account_id")),
                    rs.getObject("credit_note_id",Long.class),rs.getObject("credit_note_entry_id",Long.class),
                    rs.getObject("reversal_entry_id",Long.class),rs.getObject("reversal_date",LocalDate.class),
                    rs.getString("reversal_reason"),rs.getObject("active_asset_id",Long.class));
        },t,c,r.saleId(),asset),"Cessione non disponibile.");
        r.requireChronology(s.date());
        if(s.reversalEntry()!=null) {
            if(!r.isReplay(r.saleId(),s.reversalDate(),s.reversalReason()) || s.creditNote()==null
                    || s.creditEntry()==null || s.activeAsset()!=null)
                throw new BusinessException("Storno storico incoerente.");
            return new Replay(r.saleId(),s.creditNote(),s.creditEntry(),s.reversalEntry());
        }
        if(s.creditNote()!=null || s.creditEntry()!=null || s.reversalDate()!=null || s.reversalReason()!=null
                || s.activeAsset()==null || s.activeAsset()!=asset)
            throw new BusinessException("Stato cessione incoerente.");
        var a=s.amounts();
        one(jdbc.queryForList("""
                SELECT d.journal_entry_id FROM fixed_asset_disposal d
                WHERE d.asset_id=? AND d.journal_entry_id=? AND d.loss_amount=?
                  AND NOT EXISTS (SELECT 1 FROM fixed_asset_disposal_reversal x WHERE x.original_entry_id=d.journal_entry_id)
                FOR UPDATE
                """,Long.class,asset,s.saleEntry(),a.lossAmount()),"Dismissione attiva non coerente.");
        one(jdbc.queryForList("""
                SELECT id FROM fixed_asset WHERE tenant_id=? AND company_id=? AND id=? AND acquisition_cost=?
                """,Long.class,t,c,asset,a.historicalCost()),"Costo storico incoerente.");
        var quotas=jdbc.query("""
                SELECT j.total_debit,j.total_credit,j.posted,j.currency_code,j.causal_code,j.tenant_id,j.company_id,j.entry_date
                FROM fixed_asset_depreciation d JOIN journal_entry j ON j.id=d.journal_entry_id
                WHERE d.asset_id=? AND NOT EXISTS (SELECT 1 FROM fixed_asset_depreciation_reversal x WHERE x.original_entry_id=j.id)
                """,(rs,n)->{
            BigDecimal v=rs.getBigDecimal(1);
            if(v==null || v.signum()<=0 || v.compareTo(rs.getBigDecimal(2))!=0 || !rs.getBoolean(3)
                    || !"EUR".equals(rs.getString(4)) || !"FIXED_ASSET_DEPRECIATION".equals(rs.getString(5))
                    || rs.getLong(6)!=t || rs.getLong(7)!=c || rs.getObject(8,LocalDate.class).isAfter(s.date()))
                throw new BusinessException("Quote storiche incoerenti.");
            return v;
        },asset);
        if(quotas.stream().reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(a.accumulatedDepreciation())!=0)
            throw new BusinessException("Fondo storico incoerente.");
        Invoice invoice=one(jdbc.query("""
                SELECT customer_id,invoice_number FROM invoice WHERE tenant_id=? AND company_id=? AND id=?
                AND origin_type='FIXED_ASSET_SALE' AND status='ISSUED' AND currency_code='EUR'
                AND sales_order_id IS NULL AND delivery_note_id IS NULL AND invoice_date=?
                AND subtotal_amount=? AND tax_amount=? AND total_amount=? FOR UPDATE
                """,(rs,n)->new Invoice(rs.getLong(1),rs.getString(2)),t,c,s.invoice(),s.date(),
                a.proceedsNet(),a.taxAmount(),a.invoiceTotal()),"Fattura cessione incoerente.");
        var original=new FixedAssetSaleRequest(asset,invoice.customer(),s.date(),a.proceedsNet(),a.taxPct(),s.reason(),s.operationKey());
        if(!original.matchesFingerprint(t,c,s.fingerprint()))throw new BusinessException("Identità storica cessione incoerente.");
        one(jdbc.queryForList("SELECT id FROM customer WHERE tenant_id=? AND id=? FOR SHARE",Long.class,t,invoice.customer()),
                "Cliente storico non disponibile.");
        one(jdbc.queryForList("SELECT id FROM invoice_line WHERE tenant_id=? AND invoice_id=? FOR UPDATE",
                Long.class,t,s.invoice()),"Numero righe fattura incoerente.");
        String detail=one(jdbc.queryForList("""
                SELECT description FROM invoice_line WHERE tenant_id=? AND invoice_id=? AND id=? AND line_no=1
                AND quantity=1 AND unit_price=? AND discount_pct=0 AND tax_pct=? AND tax_amount=? AND line_total=?
                AND item_id IS NULL AND sales_order_line_id IS NULL AND delivery_note_line_id IS NULL
                """,String.class,t,s.invoice(),s.invoiceLine(),a.proceedsNet(),a.taxPct(),a.taxAmount(),a.proceedsNet()),
                "Riga fattura cessione incoerente.");
        absent(jdbc.queryForList("""
                SELECT id FROM credit_note WHERE tenant_id=? AND company_id=? AND credit_note_type='CUSTOMER'
                AND original_invoice_id=? FOR UPDATE
                """,Long.class,t,c,s.invoice()),"Sono già presenti note di credito sulla fattura.");
        Due due=one(jdbc.query("""
                SELECT id,status,gross_amount,paid_amount,compensated_amount,open_amount FROM payment_due
                WHERE tenant_id=? AND company_id=? AND reference_type='CUSTOMER_INVOICE' AND reference_id=?
                AND direction='RECEIVABLE' AND party_type='CUSTOMER' AND party_id=? AND currency_code='EUR'
                AND document_number=? AND document_date=? FOR UPDATE
                """,(rs,n)->new Due(rs.getLong(1),rs.getString(2),rs.getBigDecimal(3),rs.getBigDecimal(4),
                        rs.getBigDecimal(5),rs.getBigDecimal(6)),t,c,s.invoice(),invoice.customer(),invoice.number(),s.date()),
                "Scadenza originale non disponibile.");
        long movements=count("SELECT COUNT(*) FROM payment_due_transaction WHERE tenant_id=? AND company_id=? AND payment_due_id=?",t,c,due.id());
        long compensations=count("SELECT COUNT(*) FROM customer_credit_note_compensation WHERE tenant_id=? AND company_id=? AND payment_due_id=?",t,c,due.id());
        periods.requireOpen(t,c,r.reversalDate());
        // Reverse historical accounts, not the current category or chart mappings.
        // Disabled/non-postable history requires a deliberate administrative resolution.
        var ac=s.accounts();
        for(long account:List.of(ac.asset(),ac.fund(),ac.gain(),ac.loss(),ac.revenue(),ac.receivable(),ac.vat()))
            one(jdbc.queryForList("SELECT id FROM account WHERE tenant_id=? AND company_id=? AND id=? AND active=1 AND leaf_account=1 FOR UPDATE",
                    Long.class,t,c,account),"Conto storico non movimentabile.");
        var invLines=journal(t,c,s.invoiceEntry(),s.date(),"SALES_INVOICE","CUSTOMER_INVOICE",s.invoice(),a.invoiceTotal());
        var saleLines=journal(t,c,s.saleEntry(),s.date(),"FIXED_ASSET_SALE","FIXED_ASSET_SALE",asset,a.disposalTotal());
        var plan=FixedAssetSaleReversalPlan.calculate(r,original,a,ac,invLines,saleLines,
                new FixedAssetSaleReversalPlan.Due(due.status(),due.gross(),due.paid(),due.compensated(),due.open(),movements,compensations));
        return new Prepared(t,c,r,asset,s.invoice(),s.invoiceLine(),invoice.customer(),due.id(),s.saleEntry(),invoice.number(),detail,plan);
    }

    private List<Line> journal(long t,long c,long id,LocalDate date,String causal,String reference,long ref,BigDecimal total) {
        one(jdbc.queryForList("""
                SELECT id FROM journal_entry WHERE tenant_id=? AND company_id=? AND id=? AND entry_date=?
                AND causal_code=? AND reference_type=? AND reference_id=? AND posted=1 AND currency_code='EUR'
                AND total_debit=? AND total_credit=? FOR UPDATE
                """,Long.class,t,c,id,date,causal,reference,ref,total,total),"Scrittura storica incoerente.");
        return jdbc.query("""
                SELECT account_id,debit_amount,credit_amount FROM journal_entry_line
                WHERE tenant_id=? AND company_id=? AND journal_entry_id=? ORDER BY line_no FOR UPDATE
                """,(rs,n)->new Line(rs.getLong(1),rs.getBigDecimal(2),rs.getBigDecimal(3)),t,c,id);
    }
    private long count(String sql,Object...args) {
        Long v=jdbc.queryForObject(sql,Long.class,args);
        if(v==null || v<0)throw new BusinessException("Conteggio storico non valido.");
        return v;
    }
    private static <T>T one(List<T> rows,String error) {
        if(rows.size()!=1)throw new BusinessException(error);
        return rows.getFirst();
    }
    private static void absent(List<?> rows,String error) {
        if(!rows.isEmpty())throw new BusinessException(error);
    }
}
