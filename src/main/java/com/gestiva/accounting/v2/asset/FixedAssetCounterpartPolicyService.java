package com.gestiva.accounting.v2.asset;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixedAssetCounterpartPolicyService {

    public enum Purpose {
        DIRECT_ACQUISITION,
        OPENING_BALANCE
    }

    public record Counterpart(
            long accountId,
            String code,
            String name,
            String accountType,
            String nature,
            boolean active) {
    }

    private record Scope(long tenantId, long companyId) {
    }

    private record Account(
            long id,
            boolean active,
            boolean leaf) {
    }

    private record Policy(
            long id,
            boolean active) {
    }

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public FixedAssetCounterpartPolicyService(
            JdbcTemplate jdbc,
            TenantContext tenantContext,
            CompanyContext companyContext) {

        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true)
    public List<Counterpart> available(Purpose purpose) {

        requirePurpose(purpose);
        Scope scope = scope();

        return jdbc.query("""
                SELECT a.id, a.code, a.name,
                       a.account_type, a.nature,
                       p.active+0 AS policy_active
                FROM fixed_asset_counterpart_policy p
                JOIN account a
                  ON a.tenant_id = p.tenant_id
                 AND a.company_id = p.company_id
                 AND a.id = p.account_id
                WHERE p.tenant_id = ?
                  AND p.company_id = ?
                  AND p.purpose = ?
                  AND p.active = 1
                  AND a.active = 1
                  AND a.leaf_account = 1
                ORDER BY a.code, a.id
                """,
                (rs, rowNum) -> new Counterpart(
                        rs.getLong("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getString("account_type"),
                        rs.getString("nature"),
                        rs.getInt("policy_active") == 1),
                scope.tenantId(),
                scope.companyId(),
                purpose.name());
    }

    @Transactional(readOnly = true)
    public List<Counterpart> configured(Purpose purpose) {

        requireAdministrator();
        requirePurpose(purpose);

        Scope scope = scope();

        return jdbc.query("""
                SELECT a.id, a.code, a.name,
                       a.account_type, a.nature,
                       p.active+0 AS policy_active
                FROM fixed_asset_counterpart_policy p
                JOIN account a
                  ON a.tenant_id = p.tenant_id
                 AND a.company_id = p.company_id
                 AND a.id = p.account_id
                WHERE p.tenant_id = ?
                  AND p.company_id = ?
                  AND p.purpose = ?
                ORDER BY a.code, a.id
                """,
                (rs, rowNum) -> new Counterpart(
                        rs.getLong("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getString("account_type"),
                        rs.getString("nature"),
                        rs.getInt("policy_active") == 1),
                scope.tenantId(),
                scope.companyId(),
                purpose.name());
    }

    @Transactional
    public void enable(Purpose purpose, long accountId) {

        requireAdministrator();
        requirePurpose(purpose);
        requireAccountId(accountId);

        Scope scope = scope();

        lockCompany(scope);

        Account account = lockAccount(scope, accountId);

        requireUsableAccount(account);

        Policy policy = lockPolicy(scope, purpose, accountId);

        if (policy == null) {

            int inserted = jdbc.update("""
                    INSERT INTO fixed_asset_counterpart_policy
                        (tenant_id, company_id, purpose,
                         account_id, active)
                    VALUES (?, ?, ?, ?, 1)
                    """,
                    scope.tenantId(),
                    scope.companyId(),
                    purpose.name(),
                    accountId);

            requireSingleWrite(inserted);
            return;
        }

        if (policy.active()) {
            return;
        }

        updateStatus(scope, purpose, accountId, policy, true);
    }

    @Transactional
    public void disable(Purpose purpose, long accountId) {

        requireAdministrator();
        requirePurpose(purpose);
        requireAccountId(accountId);

        Scope scope = scope();

        lockCompany(scope);

        lockAccount(scope, accountId);

        Policy policy = lockPolicy(scope, purpose, accountId);

        if (policy == null || !policy.active()) {
            return;
        }

        updateStatus(scope, purpose, accountId, policy, false);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void requireAllowedForPosting(
            Purpose purpose,
            long accountId) {

        requirePurpose(purpose);
        requireAccountId(accountId);

        Scope scope = scope();

        lockCompany(scope);

        Account account = lockAccount(scope, accountId);

        requireUsableAccount(account);

        Policy policy = lockPolicy(scope, purpose, accountId);

        if (policy == null || !policy.active()) {
            throw new BusinessException(
                    "Contropartita non autorizzata per "
                    + "questa operazione sui cespiti.");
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

    private void requireAdministrator() {

        var user = tenantContext.getCurrentUserOrNull();

        if (user == null
                || user.getUserId() == null
                || user.getAuthorities().stream()
                    .noneMatch(role ->
                        "ROLE_ADMIN".equals(role.getAuthority()))) {

            throw new AccessDeniedException(
                    "Solo un amministratore può configurare "
                    + "le contropartite dei cespiti.");
        }
    }

    private void lockCompany(Scope scope) {

        List<Long> companies = jdbc.query("""
                SELECT id
                FROM company
                WHERE tenant_id = ?
                  AND id = ?
                FOR UPDATE
                """,
                (rs, rowNum) -> rs.getLong("id"),
                scope.tenantId(),
                scope.companyId());

        if (companies.size() != 1) {
            throw new AccessDeniedException(
                    "Società non disponibile.");
        }
    }

    private Account lockAccount(Scope scope, long accountId) {

        List<Account> accounts = jdbc.query("""
                SELECT id,
                       active+0 AS active,
                       leaf_account+0 AS leaf
                FROM account
                WHERE tenant_id = ?
                  AND company_id = ?
                  AND id = ?
                FOR UPDATE
                """,
                (rs, rowNum) -> new Account(
                        rs.getLong("id"),
                        rs.getInt("active") == 1,
                        rs.getInt("leaf") == 1),
                scope.tenantId(),
                scope.companyId(),
                accountId);

        if (accounts.size() != 1) {
            throw new BusinessException(
                    "Conto non disponibile nella società selezionata.");
        }

        return accounts.get(0);
    }

    private Policy lockPolicy(
            Scope scope,
            Purpose purpose,
            long accountId) {

        List<Policy> policies = jdbc.query("""
                SELECT id, active+0 AS active
                FROM fixed_asset_counterpart_policy
                WHERE tenant_id = ?
                  AND company_id = ?
                  AND purpose = ?
                  AND account_id = ?
                FOR UPDATE
                """,
                (rs, rowNum) -> new Policy(
                        rs.getLong("id"),
                        rs.getInt("active") == 1),
                scope.tenantId(),
                scope.companyId(),
                purpose.name(),
                accountId);

        if (policies.size() > 1) {
            throw new IllegalStateException(
                    "Configurazione contropartita duplicata.");
        }

        return policies.isEmpty() ? null : policies.get(0);
    }

    private void updateStatus(
            Scope scope,
            Purpose purpose,
            long accountId,
            Policy policy,
            boolean enabled) {

        int updated = jdbc.update("""
                UPDATE fixed_asset_counterpart_policy
                SET active = ?
                WHERE id = ?
                  AND tenant_id = ?
                  AND company_id = ?
                  AND purpose = ?
                  AND account_id = ?
                """,
                enabled,
                policy.id(),
                scope.tenantId(),
                scope.companyId(),
                purpose.name(),
                accountId);

        requireSingleWrite(updated);
    }

    private static void requirePurpose(Purpose purpose) {

        if (purpose == null) {
            throw new BusinessException(
                    "Indica la finalità della contropartita.");
        }
    }

    private static void requireAccountId(long accountId) {

        if (accountId <= 0) {
            throw new BusinessException(
                    "Indica un conto di contropartita valido.");
        }
    }

    private static void requireUsableAccount(Account account) {

        if (!account.active() || !account.leaf()) {
            throw new BusinessException(
                    "La contropartita deve essere "
                    + "un conto attivo e di dettaglio.");
        }
    }

    private static void requireSingleWrite(int affectedRows) {

        if (affectedRows != 1) {
            throw new IllegalStateException(
                    "Aggiornamento della contropartita non riuscito.");
        }
    }
}
