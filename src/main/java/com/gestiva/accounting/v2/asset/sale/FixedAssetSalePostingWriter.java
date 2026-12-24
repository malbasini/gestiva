package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePreparationService.Prepared;
import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePostingPlan.Line;
import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.sql.Statement;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Package-internal writer. All SQL uses the same Spring-bound connection/transaction.
 * No independent commit, asynchronous work or generic document workflows.
 */
@Component
class FixedAssetSalePostingWriter {
    private final JdbcTemplate jdbc;
    FixedAssetSalePostingWriter(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private record Sequence(long id, long number, int padding, String prefix) {}

    long post(Prepared p) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                || !Integer.valueOf(Connection.TRANSACTION_READ_COMMITTED)
                        .equals(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel()))
            throw new BusinessException("La cessione richiede una transazione scrivibile READ COMMITTED.");
        var r = p.request();
        var a = p.plan().amounts();
        var c = p.accounts();
        long t = p.tenantId(), company = p.companyId(), asset = r.assetId();
        LocalDate date = r.saleDate();
        LocalDate due = date.plusDays(30);
        if (due.getYear() > 9999) throw new BusinessException("Scadenza oltre l'anno 9999.");
        String detail = "Cessione cespite " + asset + " - " + p.description();
        if (detail.codePointCount(0,detail.length()) > 255)
            throw new BusinessException("Descrizione cessione troppo lunga.");
        // Lock existing numbering rows. Never create missing sequences implicitly.
        Sequence inv = lockSequence(t,company,"SALES_INVOICE");
        Sequence je = lockSequence(t,company,"JOURNAL_ENTRY");
        String invoiceNo = number(inv.prefix(),inv.number(),inv.padding());
        String invoiceEntryNo = number(je.prefix(),je.number(),je.padding());
        if (inv.number()==Long.MAX_VALUE || je.number()>Long.MAX_VALUE-2)
            throw new BusinessException("Numeratore esaurito.");
        String saleEntryNo = number(je.prefix(),je.number()+1,je.padding());
        reserve(t,company,inv,1);
        reserve(t,company,je,2);

        long invoiceId = insert("""
                INSERT INTO invoice (tenant_id,company_id,origin_type,customer_id,invoice_number,
                    invoice_date,status,currency_code,subtotal_amount,tax_amount,total_amount,notes,created_at,updated_at)
                VALUES (?,?,'FIXED_ASSET_SALE',?,?,?,'ISSUED','EUR',?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,company,r.customerId(),invoiceNo,date,a.proceedsNet(),a.taxAmount(),a.invoiceTotal(),r.reason());
        long lineId = insert("""
                INSERT INTO invoice_line (tenant_id,invoice_id,line_no,description,quantity,unit_price,
                    discount_pct,tax_pct,tax_amount,line_total)
                VALUES (?,?,1,?,1,?,0,?,?,?)
                """,t,invoiceId,detail,a.proceedsNet(),a.taxPct(),a.taxAmount(),a.proceedsNet());
        insert("""
                INSERT INTO payment_due (tenant_id,company_id,direction,party_type,party_id,
                    document_number,document_date,due_date,reference_type,reference_id,currency_code,
                    gross_amount,paid_amount,compensated_amount,open_amount,status,notes,created_at,updated_at)
                VALUES (?,?,'RECEIVABLE','CUSTOMER',?,?,?,?,'CUSTOMER_INVOICE',?,'EUR',?,0,0,?,'OPEN',?,
                    CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,company,r.customerId(),invoiceNo,date,due,invoiceId,a.invoiceTotal(),a.invoiceTotal(),
                "Scadenza generata da fattura cliente");

        long invoiceEntry = journal(t,company,invoiceEntryNo,date,FixedAssetSalePostingPlan.INVOICE_CAUSAL,
                "CUSTOMER_INVOICE",invoiceId,"Fattura cliente "+invoiceNo,r.reason(),a.invoiceTotal(),p.plan().invoiceLines());
        long saleEntry = journal(t,company,saleEntryNo,date,FixedAssetSalePostingPlan.SALE_CAUSAL,
                "FIXED_ASSET_SALE",asset,detail,r.reason(),a.disposalTotal(),p.plan().saleLines());

        // V25 is the current disposal anchor; old V26 reversals and V33 history are immutable.
        List<Long> anchor = jdbc.queryForList("""
                SELECT d.journal_entry_id FROM fixed_asset_disposal d
                JOIN fixed_asset f ON f.id=d.asset_id
                WHERE f.tenant_id=? AND f.company_id=? AND d.asset_id=? FOR UPDATE
                """,Long.class,t,company,asset);
        if (anchor.isEmpty()) {
            single(jdbc.update("INSERT INTO fixed_asset_disposal (asset_id,journal_entry_id,loss_amount) VALUES (?,?,?)",
                    asset,saleEntry,a.lossAmount()));
        } else {
            if(anchor.size()!=1)throw new IllegalStateException("Dismissione corrente ambigua.");
            single(jdbc.update("""
                    UPDATE fixed_asset_disposal d JOIN fixed_asset f ON f.id=d.asset_id
                    SET d.journal_entry_id=?,d.loss_amount=?
                    WHERE f.tenant_id=? AND f.company_id=? AND d.asset_id=? AND d.journal_entry_id=?
                    AND EXISTS (SELECT 1 FROM fixed_asset_disposal_reversal x
                                WHERE x.original_entry_id=d.journal_entry_id AND x.asset_id=d.asset_id)
                    """,saleEntry,a.lossAmount(),t,company,asset,anchor.getFirst()));
        }
        // Insert last. V33 constraints independently verify scope, amounts and uniqueness.
        return insert("""
                INSERT INTO fixed_asset_sale (tenant_id,company_id,asset_id,operation_key,request_fingerprint,
                    sale_date,reason,invoice_id,invoice_line_id,invoice_entry_id,sale_entry_id,
                    historical_cost,accumulated_depreciation,carrying_amount,proceeds_net,tax_pct,tax_amount,
                    invoice_total,gain_amount,loss_amount,asset_account_id,fund_account_id,gain_account_id,
                    loss_account_id,revenue_account_id,receivable_account_id,vat_account_id)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """,t,company,asset,r.operationKey(),r.fingerprint(t,company),date,r.reason(),invoiceId,lineId,
                invoiceEntry,saleEntry,a.historicalCost(),a.accumulatedDepreciation(),a.carryingAmount(),
                a.proceedsNet(),a.taxPct(),a.taxAmount(),a.invoiceTotal(),a.gainAmount(),a.lossAmount(),
                c.asset(),c.fund(),c.gain(),c.loss(),c.revenue(),c.receivable(),c.vat());
    }

    private Sequence lockSequence(long t,long c,String type) {
        var rows=jdbc.query("""
                SELECT id,next_number,padding_size,prefix FROM document_sequence
                WHERE tenant_id=? AND company_id=? AND document_type=? FOR UPDATE
                """,(rs,n)->new Sequence(rs.getLong(1),rs.getLong(2),rs.getInt(3),rs.getString(4)),t,c,type);
        if(rows.size()!=1)throw new BusinessException("Numeratore non configurato: "+type);
        return rows.getFirst();
    }
    static String number(String prefix,long n,int padding) {
        if(n<=0 || padding<1 || padding>50)throw new BusinessException("Numeratore non valido.");
        String digits=Long.toString(n);
        String result=(prefix==null?"":prefix)+"0".repeat(Math.max(0,padding-digits.length()))+digits;
        if(result.length()>50 || result.isBlank())throw new BusinessException("Numero documento troppo lungo.");
        return result;
    }
    private void reserve(long t,long c,Sequence s,int count) {
        single(jdbc.update("""
                UPDATE document_sequence SET next_number=?,updated_at=CURRENT_TIMESTAMP
                WHERE tenant_id=? AND company_id=? AND id=? AND next_number=?
                """,Math.addExact(s.number(),count),t,c,s.id(),s.number()));
    }

    private long journal(long t,long c,String number,LocalDate date,String causal,String reference,long ref,
                         String description,String notes,BigDecimal total,List<Line> lines) {
        long id=insert("""
                INSERT INTO journal_entry (tenant_id,company_id,entry_number,entry_date,causal_code,
                    description,reference_type,reference_id,currency_code,total_debit,total_credit,posted,
                    notes,created_at,updated_at)
                VALUES (?,?,?,?,?,?,?,?,'EUR',?,?,1,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,c,number,date,causal,description,reference,ref,total,total,notes);
        int n=1;
        for(var l:lines)single(jdbc.update("""
                INSERT INTO journal_entry_line (tenant_id,company_id,journal_entry_id,line_no,account_id,
                    description,debit_amount,credit_amount,created_at,updated_at)
                VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,c,id,n++,l.accountId(),description,l.debit(),l.credit()));
        return id;
    }

    private long insert(String sql,Object... args) {
        var key=new GeneratedKeyHolder();
        int n=jdbc.update(conn->{
            var ps=conn.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
            try {
                for(int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
                return ps;
            } catch(java.sql.SQLException | RuntimeException e) {
                try {ps.close();}catch(java.sql.SQLException close){e.addSuppressed(close);}
                throw e;
            }
        },key);
        single(n);
        Number id=key.getKey();
        if(id==null || id.longValue()<=0)throw new IllegalStateException("Identificativo generato mancante.");
        return id.longValue();
    }
    private static void single(int n) {
        if(n!=1)throw new IllegalStateException("Scrittura cessione non univoca: "+n);
    }
}
