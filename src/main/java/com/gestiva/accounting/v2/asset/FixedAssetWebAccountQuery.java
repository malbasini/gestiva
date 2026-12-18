package com.gestiva.accounting.v2.asset;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
@Component
public class FixedAssetWebAccountQuery {
 private final JdbcTemplate jdbc; private final TenantContext tenant; private final CompanyContext company;
 public FixedAssetWebAccountQuery(JdbcTemplate jdbc,TenantContext tenant,CompanyContext company){this.jdbc=jdbc;this.tenant=tenant;this.company=company;}
 public record Option(long id,String code,String name){}
 public String scope(){return tenant.getCurrentTenantId()+":"+company.requireCurrentCompanyId();}
 public List<Option> options(){return jdbc.query("SELECT id,code,name FROM account WHERE tenant_id=? AND company_id=? AND active=1 AND leaf_account=1 ORDER BY code,id",(rs,n)->new Option(rs.getLong(1),rs.getString(2),rs.getString(3)),tenant.getCurrentTenantId(),company.requireCurrentCompanyId());}
}
