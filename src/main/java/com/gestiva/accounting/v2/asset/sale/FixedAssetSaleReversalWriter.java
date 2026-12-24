package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.sale.FixedAssetSaleReversalPreparationService.Prepared;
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
class FixedAssetSaleReversalWriter {
    private final JdbcTemplate jdbc;
    FixedAssetSaleReversalWriter(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private record Sequence(long id, long number, int padding, String prefix) {}

    FixedAssetSaleReversalService.Result post(Prepared p) {
        FixedAssetSaleReversalPreparationService.requireTransaction();
        var r=p.request(); var plan=p.plan(); var a=plan.creditNote(); var settlement=plan.settlement();
        long t=p.tenantId(),c=p.companyId();
        LocalDate date=r.reversalDate();
        Sequence cn=lockSequence(t,c,"CUSTOMER_CREDIT_NOTE"),je=lockSequence(t,c,"JOURNAL_ENTRY");
        String noteNo=number(cn.prefix(),cn.number(),cn.padding());
        if(cn.number()==Long.MAX_VALUE || je.number()>Long.MAX_VALUE-2)
            throw new BusinessException("Numeratore esaurito.");
        String creditEntryNo=number(je.prefix(),je.number(),je.padding());
        String reversalNo=number(je.prefix(),je.number()+1,je.padding());
        reserve(t,c,cn,1);reserve(t,c,je,2);
        String detail="Storno cessione cespite "+p.assetId()+" - fattura "+p.invoiceNumber();
        long note=insert("""
                INSERT INTO credit_note (tenant_id,company_id,credit_note_type,credit_note_number,credit_note_date,
                    original_invoice_id,party_id,status,currency_code,reason,subtotal_amount,tax_amount,total_amount,created_at,updated_at)
                VALUES (?,?,'CUSTOMER',?,?,?,?,'REGISTERED','EUR',?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,c,noteNo,date,p.invoiceId(),p.customerId(),r.reason(),a.net(),a.tax(),a.gross());
        insert("""
                INSERT INTO credit_note_line (tenant_id,company_id,credit_note_id,original_invoice_line_id,line_no,
                  description,quantity,unit_price,discount_pct,tax_pct,line_subtotal,tax_amount,line_total,created_at,updated_at)
                VALUES (?,?,?,?,1,?,1,?,0,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,c,note,p.invoiceLineId(),p.lineDescription(),a.net(),a.taxPct(),a.net(),a.tax(),a.gross());
        long creditEntry=journal(t,c,creditEntryNo,date,"CUSTOMER_CREDIT_NOTE","CUSTOMER_CREDIT_NOTE",note,
                "Nota di credito cliente "+noteNo,r.reason(),a.gross(),plan.creditNoteLines());
        long reversal=journal(t,c,reversalNo,date,FixedAssetSalePostingPlan.SALE_REVERSAL_CAUSAL,
                FixedAssetSalePostingPlan.SALE_REVERSAL_CAUSAL,p.originalSaleEntryId(),
                detail,r.reason(),plan.assetReversalTotal(),plan.assetReversalLines());
        // Position is born fully settled by the separately traceable compensation, never by a cash receipt.
        long pos=insert("""
                INSERT INTO credit_note_financial_position (tenant_id,company_id,credit_note_id,position_type,currency_code,
                    original_amount,compensated_amount,refunded_amount,available_amount,status,created_at,updated_at)
                VALUES (?,?,?,'CUSTOMER','EUR',?,?,0,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,c,note,a.gross(),settlement.compensated(),settlement.creditAvailable(),settlement.creditStatus());
        insert("""
                INSERT INTO customer_credit_note_compensation (tenant_id,company_id,credit_note_financial_position_id,
                    payment_due_id,operation_key,compensation_date,amount,notes,created_at,updated_at)
                VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """,t,c,pos,p.dueId(),"FA-SALE-REVERSAL:"+r.saleId(),date,settlement.compensated(),detail);
        single(jdbc.update("""
                UPDATE payment_due SET compensated_amount=?,open_amount=?,status=?,updated_at=CURRENT_TIMESTAMP
                WHERE tenant_id=? AND company_id=? AND id=? AND reference_type='CUSTOMER_INVOICE' AND reference_id=?
                  AND status='OPEN' AND gross_amount=? AND paid_amount=0 AND compensated_amount=0 AND open_amount=?
                """,settlement.compensated(),settlement.dueOpen(),settlement.dueStatus(),t,c,p.dueId(),p.invoiceId(),a.gross(),a.gross()));
        // V26 opens the existing disposal anchor; V33 requires this exact pair before setting reversal metadata.
        single(jdbc.update("""
                INSERT INTO fixed_asset_disposal_reversal (original_entry_id,reversal_entry_id,asset_id)
                VALUES (?,?,?)
                """,p.originalSaleEntryId(),reversal,p.assetId()));
        single(jdbc.update("""
                UPDATE fixed_asset_sale SET credit_note_id=?,credit_note_entry_id=?,reversal_entry_id=?,
                    reversal_date=?,reversal_reason=?,reversed_at=CURRENT_TIMESTAMP
                WHERE tenant_id=? AND company_id=? AND id=? AND asset_id=? AND invoice_id=? AND sale_entry_id=?
                    AND reversal_entry_id IS NULL AND active_asset_id=?
                """,note,creditEntry,reversal,date,r.reason(),t,c,r.saleId(),p.assetId(),p.invoiceId(),p.originalSaleEntryId(),p.assetId()));
        return new FixedAssetSaleReversalService.Result(r.saleId(),note,creditEntry,reversal,false);
    }

    private Sequence lockSequence(long t,long c,String type) {
        var rows=jdbc.query("""
                SELECT id,next_number,padding_size,prefix FROM document_sequence
                WHERE tenant_id=? AND company_id=? AND document_type=? FOR UPDATE
                """,(rs,n)->new Sequence(rs.getLong(1),rs.getLong(2),rs.getInt(3),rs.getString(4)),t,c,type);
        if(rows.size()!=1)throw new BusinessException("Numeratore non configurato: "+type);
        return rows.getFirst();
    }
    private static String number(String prefix,long n,int padding) {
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
