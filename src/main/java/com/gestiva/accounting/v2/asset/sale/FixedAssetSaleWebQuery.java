package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.FixedAssetService;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Presentation only: posting eligibility is always rechecked by the transactional coordinator. */
@Service
@Transactional(readOnly = true)
public class FixedAssetSaleWebQuery {
    private final FixedAssetService assets;
    private final FixedAssetSaleRepository sales;
    private final JdbcTemplate jdbc;
    private final TenantContext tenant;
    private final CompanyContext company;

    public FixedAssetSaleWebQuery(FixedAssetService assets, FixedAssetSaleRepository sales,
            JdbcTemplate jdbc, TenantContext tenant, CompanyContext company) {
        this.assets=assets; this.sales=sales; this.jdbc=jdbc; this.tenant=tenant; this.company=company;
    }

    private record Scope(long tenant, long company) {
        String token() { return tenant+":"+company; }
    }
    private Scope current() {
        Long t=tenant.getCurrentTenantId(), c=company.requireCurrentCompanyId();
        if(t==null || t<=0 || c==null || c<=0) throw new BusinessException("Società non disponibile.");
        return new Scope(t,c);
    }

    public record CustomerOption(long id, String name) {}
    public record Page(FixedAssetService.Asset asset, List<FixedAssetSale> history,
            List<CustomerOption> customers, String scope) {
        public boolean canSell() {
            return asset.disposal()==null && history.stream().noneMatch(FixedAssetSale::isActive);
        }
    }

    public String scope() { return current().token(); }

    public Page page(long assetId) {
        Scope s=current();
        if(assetId<=0) throw new BusinessException("Cespite non disponibile.");
        var asset=assets.view(0,null,assetId).selected();
        if(asset==null || asset.id()!=assetId) throw new BusinessException("Cespite non disponibile.");
        var history=sales.findByTenantIdAndCompanyIdAndAssetIdOrderBySaleDateDescIdDesc(s.tenant(),s.company(),assetId);
        var customers=asset.disposal()==null && history.stream().noneMatch(FixedAssetSale::isActive)
                ? jdbc.query("SELECT id,name FROM customer WHERE tenant_id=? ORDER BY name,id",
                    (rs,n)->new CustomerOption(rs.getLong(1),rs.getString(2)),s.tenant())
                : List.<CustomerOption>of();
        return new Page(asset,List.copyOf(history),List.copyOf(customers),s.token());
    }

    public void requireSaleForAsset(long assetId, long saleId) {
        Scope s=current();
        var sale=sales.findByTenantIdAndCompanyIdAndId(s.tenant(),s.company(),saleId)
                .orElseThrow(()->new BusinessException("Cessione non disponibile per questo cespite."));
        if(!Long.valueOf(assetId).equals(sale.getAssetId()))
            throw new BusinessException("Cessione non disponibile per questo cespite.");
    }
}
