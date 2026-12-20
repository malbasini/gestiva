package com.gestiva.accounting.v2.asset;

import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountRole;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixedAssetAccountRoleService {

    public record AccountOption(
            long accountId,
            String code,
            String name,
            String accountType,
            String nature,
            boolean active,
            boolean accountActive,
            boolean leafAccount,
            boolean compatible) {
    }

    private record Scope(long tenantId, long companyId) {
    }

    private record Requirements(
            String type,
            String nature,
            String label,
            String categoryColumn) {
    }

    private record Account(
            long id,
            String type,
            String nature,
            boolean active,
            boolean leaf) {
    }

    private record Policy(long id, boolean active) {
    }

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public FixedAssetAccountRoleService(
            JdbcTemplate jdbc,
            TenantContext tenantContext,
            CompanyContext companyContext) {

        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true)
    public List<AccountOption> available(AccountRole role) {

        Requirements r = requirements(role);
        Scope s = scope();

        return jdbc.query("""
                SELECT a.id, a.code, a.name,
                       a.account_type, a.nature,
                       p.active+0 AS policy_active,
                       a.active+0 AS account_active,
                       a.leaf_account+0 AS account_leaf
                FROM fixed_asset_account_role p
                JOIN account a
                  ON a.tenant_id=p.tenant_id
                 AND a.company_id=p.company_id
                 AND a.id=p.account_id
                WHERE p.tenant_id=?
                  AND p.company_id=?
                  AND p.account_role=?
                  AND p.active=1
                  AND a.active=1
                  AND a.leaf_account=1
                  AND a.account_type=?
                  AND a.nature=?
                ORDER BY a.code, a.id
                """,
                (rs, row) -> mapOption(rs, r),
                s.tenantId(), s.companyId(),
                role.name(), r.type(), r.nature());
    }

    @Transactional(readOnly = true)
    public List<AccountOption> candidates(AccountRole role) {

        requireAdministrator();

        Requirements r = requirements(role);
        Scope s = scope();

        return jdbc.query("""
                SELECT a.id, a.code, a.name,
                       a.account_type, a.nature,
                       COALESCE(p.active+0, 0) AS policy_active,
                       a.active+0 AS account_active,
                       a.leaf_account+0 AS account_leaf
                FROM account a
                LEFT JOIN fixed_asset_account_role p
                  ON p.tenant_id=a.tenant_id
                 AND p.company_id=a.company_id
                 AND p.account_id=a.id
                 AND p.account_role=?
                WHERE a.tenant_id=?
                  AND a.company_id=?
                  AND a.active=1
                  AND a.leaf_account=1
                  AND a.account_type=?
                  AND a.nature=?
                  AND (p.id IS NULL OR p.active=0)
                ORDER BY a.code, a.id
                """,
                (rs, row) -> mapOption(rs, r),
                role.name(),
                s.tenantId(), s.companyId(),
                r.type(), r.nature());
    }

    @Transactional(readOnly = true)
    public List<AccountOption> configured(AccountRole role) {

        requireAdministrator();

        Requirements r = requirements(role);
        Scope s = scope();

        return jdbc.query("""
                SELECT a.id, a.code, a.name,
                       a.account_type, a.nature,
                       p.active+0 AS policy_active,
                       a.active+0 AS account_active,
                       a.leaf_account+0 AS account_leaf
                FROM fixed_asset_account_role p
                JOIN account a
                  ON a.tenant_id=p.tenant_id
                 AND a.company_id=p.company_id
                 AND a.id=p.account_id
                WHERE p.tenant_id=?
                  AND p.company_id=?
                  AND p.account_role=?
                ORDER BY a.code, a.id
                """,
                (rs, row) -> mapOption(rs, r),
                s.tenantId(), s.companyId(), role.name());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void enable(AccountRole role, long accountId) {

        requireAdministrator();

        Requirements r = requirements(role);
        requireAccountId(accountId);

        Scope s = scope();

        lockCompany(s);

        Account account = lockAccount(s, accountId);
        requireCompatibleAccount(account, r);

        Policy policy = lockPolicy(s, role, accountId);

        if (policy == null) {

            int inserted = jdbc.update("""
                    INSERT INTO fixed_asset_account_role
                        (tenant_id, company_id, account_id,
                         account_role, active)
                    VALUES (?, ?, ?, ?, 1)
                    """,
                    s.tenantId(), s.companyId(),
                    accountId, role.name());

            requireSingleWrite(inserted);
            return;
        }

        if (policy.active()) {
            return;
        }

        updateStatus(s, role, accountId, policy, true);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void disable(AccountRole role, long accountId) {

        requireAdministrator();

        Requirements r = requirements(role);
        requireAccountId(accountId);

        Scope s = scope();

        lockCompany(s);

        // A disabled or incompatible account may still
        // require removal from the role configuration.
        lockAccount(s, accountId);

        Policy policy = lockPolicy(s, role, accountId);

        if (policy == null || !policy.active()) {
            return;
        }

        requireNotUsedByActiveCategory(s, r, accountId);

        updateStatus(s, role, accountId, policy, false);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void requireAllowedForPosting(
            AccountRole role,
            long accountId) {

        Requirements r = requirements(role);
        requireAccountId(accountId);

        Scope s = scope();

        lockCompany(s);

        Account account = lockAccount(s, accountId);
        requireCompatibleAccount(account, r);

        Policy policy = lockPolicy(s, role, accountId);

        if (policy == null || !policy.active()) {
            throw new BusinessException(
                    "Conto non autorizzato per il ruolo: "
                    + r.label() + ".");
        }
    }

    private void requireNotUsedByActiveCategory(
            Scope s,
            Requirements r,
            long accountId) {

        // The column identifier comes exclusively from
        // the exhaustive internal AccountRole mapping.
        String sql = """
                SELECT id
                FROM fixed_asset_category
                WHERE tenant_id=?
                  AND company_id=?
                  AND active=1
                  AND %s=?
                LIMIT 1
                FOR UPDATE
                """.formatted(r.categoryColumn());

        List<Long> matches = jdbc.queryForList(
                sql,
                Long.class,
                s.tenantId(), s.companyId(), accountId);

        if (!matches.isEmpty()) {
            throw new BusinessException(
                    "Il conto è utilizzato da una o più "
                    + "categorie cespiti attive. "
                    + "Modificare la configurazione delle "
                    + "categorie prima di disabilitarlo.");
        }
    }

    private void lockCompany(Scope s) {

        List<Long> companies = jdbc.queryForList("""
                SELECT id
                FROM company
                WHERE tenant_id=? AND id=?
                FOR UPDATE
                """,
                Long.class,
                s.tenantId(), s.companyId());

        if (companies.size() != 1) {
            throw new AccessDeniedException(
                    "Società non disponibile.");
        }
    }

    private Account lockAccount(Scope s, long accountId) {

        List<Account> accounts = jdbc.query("""
                SELECT id, account_type, nature,
                       active+0 AS account_active,
                       leaf_account+0 AS account_leaf
                FROM account
                WHERE tenant_id=?
                  AND company_id=?
                  AND id=?
                FOR UPDATE
                """,
                (rs, row) -> new Account(
                        rs.getLong("id"),
                        rs.getString("account_type"),
                        rs.getString("nature"),
                        rs.getInt("account_active") == 1,
                        rs.getInt("account_leaf") == 1),
                s.tenantId(), s.companyId(), accountId);

        if (accounts.size() != 1) {
            throw new BusinessException(
                    "Conto non disponibile nella società selezionata.");
        }

        return accounts.get(0);
    }

    private Policy lockPolicy(
            Scope s,
            AccountRole role,
            long accountId) {

        List<Policy> policies = jdbc.query("""
                SELECT id, active+0 AS policy_active
                FROM fixed_asset_account_role
                WHERE tenant_id=?
                  AND company_id=?
                  AND account_role=?
                  AND account_id=?
                FOR UPDATE
                """,
                (rs, row) -> new Policy(
                        rs.getLong("id"),
                        rs.getInt("policy_active") == 1),
                s.tenantId(), s.companyId(),
                role.name(), accountId);

        if (policies.size() > 1) {
            throw new IllegalStateException(
                    "Configurazione ruolo contabile duplicata.");
        }

        return policies.isEmpty() ? null : policies.get(0);
    }

    private void updateStatus(
            Scope s,
            AccountRole role,
            long accountId,
            Policy policy,
            boolean active) {

        int updated = jdbc.update("""
                UPDATE fixed_asset_account_role
                SET active=?
                WHERE id=?
                  AND tenant_id=?
                  AND company_id=?
                  AND account_role=?
                  AND account_id=?
                """,
                active, policy.id(),
                s.tenantId(), s.companyId(),
                role.name(), accountId);

        requireSingleWrite(updated);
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
                    .noneMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority()))) {

            throw new AccessDeniedException(
                    "Solo un amministratore può configurare "
                    + "i ruoli contabili dei cespiti.");
        }
    }

    private static Requirements requirements(AccountRole role) {

        if (role == null) {
            throw new BusinessException(
                    "Indica un ruolo contabile valido.");
        }

        return switch (role) {

            case ASSET -> new Requirements(
                    "ASSET", "DEBIT",
                    "Immobilizzazioni",
                    "asset_account_id");

            case FUND -> new Requirements(
                    "ASSET", "CREDIT",
                    "Fondo ammortamento",
                    "fund_account_id");

            case EXPENSE -> new Requirements(
                    "COST", "DEBIT",
                    "Costo ammortamento",
                    "expense_account_id");

            case GAIN -> new Requirements(
                    "REVENUE", "CREDIT",
                    "Plusvalenze",
                    "gain_account_id");

            case LOSS -> new Requirements(
                    "COST", "DEBIT",
                    "Minusvalenze",
                    "loss_account_id");
        };
    }

    private static AccountOption mapOption(
            ResultSet rs,
            Requirements r) throws SQLException {

        String type = rs.getString("account_type");
        String nature = rs.getString("nature");

        return new AccountOption(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                type,
                nature,
                rs.getInt("policy_active") == 1,
                rs.getInt("account_active") == 1,
                rs.getInt("account_leaf") == 1,
                r.type().equals(type)
                    && r.nature().equals(nature));
    }

    private static void requireCompatibleAccount(
            Account account,
            Requirements r) {

        if (!account.active() || !account.leaf()) {
            throw new BusinessException(
                    "Il conto deve essere attivo e movimentabile.");
        }

        if (!r.type().equals(account.type())
                || !r.nature().equals(account.nature())) {

            throw new BusinessException(
                    "Tipologia o natura del conto incompatibile "
                    + "con il ruolo: " + r.label() + ".");
        }
    }

    private static void requireAccountId(long accountId) {

        if (accountId <= 0) {
            throw new BusinessException(
                    "Indica un conto contabile valido.");
        }
    }

    private static void requireSingleWrite(int affectedRows) {

        if (affectedRows != 1) {
            throw new IllegalStateException(
                    "Aggiornamento ruolo contabile non riuscito.");
        }
    }
}
