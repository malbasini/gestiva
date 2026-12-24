package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.FixedAssetAccountRoleService;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountRole;
import com.gestiva.accounting.v2.period.AccountingPeriodService;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Internal preflight. Coordinator must keep the same writable transaction through posting. */
@Service
public class FixedAssetSalePreparationService {
    private final JdbcTemplate jdbc;
    private final TenantContext tenant;
    private final CompanyContext company;
    private final AccountingPeriodService periods;
    private final FixedAssetAccountRoleService roles;
    public FixedAssetSalePreparationService(JdbcTemplate jdbc, TenantContext tenant, CompanyContext company,
            AccountingPeriodService periods, FixedAssetAccountRoleService roles) {
        this.jdbc=jdbc; this.tenant=tenant; this.company=company; this.periods=periods; this.roles=roles;
    }
    public sealed interface Outcome permits Replay, Prepared {}
    public record Replay(long saleId) implements Outcome {}
    public record Prepared(long tenantId, long companyId, FixedAssetSaleRequest request, String description,
            String customerName, FixedAssetSalePostingPlan.Accounts accounts,
            FixedAssetSalePostingPlan.Plan plan) implements Outcome {}
    private record Asset(String description, BigDecimal cost, LocalDate inService, int life,
            long asset, long fund, long expense, Long gain, Long loss, LocalDate acquisition, boolean validCapitalization) {}
    private record Existing(long id, byte[] fingerprint) {}

    @Transactional(propagation=Propagation.MANDATORY)
    public Outcome prepare(FixedAssetSaleRequest request) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                || !Integer.valueOf(java.sql.Connection.TRANSACTION_READ_COMMITTED)
                        .equals(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel()))
            throw new BusinessException("La cessione richiede una transazione scrivibile READ COMMITTED.");
        if(request==null) throw new BusinessException("Dati cessione obbligatori.");
        Long t=tenant.getCurrentTenantId(), c=company.requireCurrentCompanyId();
        if(t==null || t<=0 || c==null || c<=0) throw new BusinessException("Società non disponibile.");
        long id=request.assetId();
        // Same lock order as existing lifecycle; company also serializes operation keys across assets.
        one(jdbc.queryForList("SELECT id FROM fixed_asset WHERE tenant_id=? AND company_id=? AND id=? FOR UPDATE",
                Long.class,t,c,id),"Cespite non disponibile.");
        one(jdbc.queryForList("SELECT id FROM company WHERE tenant_id=? AND id=? FOR UPDATE",
                Long.class,t,c),"Società non disponibile.");
        var existing=jdbc.query("""
                SELECT id,request_fingerprint FROM fixed_asset_sale
                WHERE tenant_id=? AND company_id=? AND operation_key=? FOR UPDATE
                """,(rs,n)->new Existing(rs.getLong(1),rs.getBytes(2)),t,c,request.operationKey());
        if(!existing.isEmpty()) {
            Existing e=one(existing,"Identificativo cessione ambiguo.");
            if(!request.matchesFingerprint(t,c,e.fingerprint()))
                throw new BusinessException("Identificativo già utilizzato per una richiesta diversa.");
            return new Replay(e.id());
        }
        if(!jdbc.queryForList("""
                SELECT id FROM fixed_asset_sale WHERE tenant_id=? AND company_id=? AND active_asset_id=? FOR UPDATE
                """,Long.class,t,c,id).isEmpty()
            || !jdbc.queryForList("""
                SELECT d.journal_entry_id FROM fixed_asset_disposal d WHERE d.asset_id=?
                AND NOT EXISTS (SELECT 1 FROM fixed_asset_disposal_reversal r WHERE r.original_entry_id=d.journal_entry_id)
                """,Long.class,id).isEmpty())
            throw new BusinessException("Il cespite risulta già dismesso o ceduto.");

        Asset a=one(jdbc.query("""
                SELECT a.description,a.acquisition_cost,a.in_service_date,a.useful_life_months,
                       a.asset_account_id,a.fund_account_id,a.expense_account_id,a.gain_account_id,a.loss_account_id,
                       j.entry_date,j.posted,j.currency_code,j.causal_code,j.total_debit,j.total_credit
                FROM fixed_asset a JOIN journal_entry j ON j.id=a.capitalization_entry_id
                  AND j.tenant_id=a.tenant_id AND j.company_id=a.company_id
                WHERE a.tenant_id=? AND a.company_id=? AND a.id=?
                """,(rs,n)->new Asset(rs.getString(1),rs.getBigDecimal(2),rs.getObject(3,LocalDate.class),
                    rs.getInt(4),rs.getLong(5),rs.getLong(6),rs.getLong(7),rs.getObject(8,Long.class),
                    rs.getObject(9,Long.class),rs.getObject(10,LocalDate.class),
                    rs.getBoolean(11) && "EUR".equals(rs.getString(12))
                        && List.of("FIXED_ASSET_CAPITALIZATION","FIXED_ASSET_DIRECT").contains(rs.getString(13))
                        && rs.getBigDecimal(2).compareTo(rs.getBigDecimal(14))==0
                        && rs.getBigDecimal(2).compareTo(rs.getBigDecimal(15))==0),t,c,id),
                "Scrittura di acquisizione non disponibile.");
        if(!a.validCapitalization() || a.gain()==null || a.loss()==null)
            throw new BusinessException("Acquisizione o conti storici del cespite non configurati.");
        var quotas=jdbc.query("""
                SELECT d.installment_no,j.entry_date,j.total_debit,j.total_credit,j.posted,j.currency_code,
                       j.causal_code,j.tenant_id,j.company_id
                FROM fixed_asset_depreciation d JOIN journal_entry j ON j.id=d.journal_entry_id
                WHERE d.asset_id=? AND NOT EXISTS (
                    SELECT 1 FROM fixed_asset_depreciation_reversal r WHERE r.original_entry_id=j.id)
                ORDER BY d.installment_no
                """,(rs,n)->new FixedAssetSaleEligibility.Quota(rs.getInt(1),rs.getObject(2,LocalDate.class),
                    rs.getBigDecimal(3),rs.getBigDecimal(4),rs.getBoolean(5) && "EUR".equals(rs.getString(6))
                    && "FIXED_ASSET_DEPRECIATION".equals(rs.getString(7)) && rs.getLong(8)==t && rs.getLong(9)==c),id);
        BigDecimal fund=FixedAssetSaleEligibility.requireMaturedPlan(a.cost(),a.acquisition(),a.inService(),a.life(),request.saleDate(),quotas);
        String customer=one(jdbc.queryForList("SELECT name FROM customer WHERE tenant_id=? AND id=? FOR SHARE",
                String.class,t,request.customerId()),"Cliente non disponibile nell'organizzazione.");
        if(customer==null || customer.isBlank()) throw new BusinessException("Denominazione cliente non valida.");
        periods.requireOpen(t,c,request.saleDate());
        roles.requireAllowedForPosting(AccountRole.ASSET,a.asset());
        roles.requireAllowedForPosting(AccountRole.FUND,a.fund());
        roles.requireAllowedForPosting(AccountRole.GAIN,a.gain());
        roles.requireAllowedForPosting(AccountRole.LOSS,a.loss());
        long revenue=account(t,c,"4100","REVENUE","CREDIT"),
             receivable=account(t,c,"1210","ASSET","DEBIT"), vat=account(t,c,"2210","LIABILITY","CREDIT");
        var accounts=new FixedAssetSalePostingPlan.Accounts(a.asset(),a.fund(),a.gain(),a.loss(),revenue,receivable,vat);
        if(List.of(a.asset(),a.fund(),a.gain(),a.loss(),revenue,receivable,vat).contains(a.expense()))
            throw new BusinessException("Conto costo ammortamento sovrapposto ai conti di cessione.");
        return new Prepared(t,c,request,a.description(),customer,accounts,
                FixedAssetSalePostingPlan.calculate(request,a.cost(),fund,accounts));
    }
    private long account(long t,long c,String code,String type,String nature) {
        return one(jdbc.queryForList("""
                SELECT id FROM account WHERE tenant_id=? AND company_id=? AND code=?
                AND account_type=? AND nature=? AND active=1 AND leaf_account=1 FOR UPDATE
                """,Long.class,t,c,code,type,nature),"Conto contabile non disponibile: "+code);
    }
    private static <T> T one(List<T> rows,String error) {
        if(rows.size()!=1) throw new BusinessException(error);
        return rows.getFirst();
    }
}
