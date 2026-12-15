package com.gestiva.accounting.v2.asset;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Comparator;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixedAssetCategoryService {

    public static final String STRAIGHT_LINE = "STRAIGHT_LINE";

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    private record Scope(long tenant, long company) {}

    public enum AccountRole {
        ASSET("ASSET", "DEBIT"),
        FUND("ASSET", "CREDIT"),
        EXPENSE("COST", "DEBIT"),
        GAIN("REVENUE", "CREDIT"),
        LOSS("COST", "DEBIT");

        private final String type;
        private final String nature;

        AccountRole(String type, String nature) {
            this.type = type;
            this.nature = nature;
        }
    }

    public record Category(
            long id,
            String code,
            String name,
            String description,
            int defaultUsefulLifeMonths,
            String depreciationMethod,
            long assetAccountId,
            long fundAccountId,
            long expenseAccountId,
            long gainAccountId,
            long lossAccountId,
            boolean active
    ) {}

    public record CategoryInput(
            String code,
            String name,
            String description,
            int defaultUsefulLifeMonths,
            String depreciationMethod,
            long assetAccountId,
            long fundAccountId,
            long expenseAccountId,
            long gainAccountId,
            long lossAccountId
    ) {}

    public record AccountOption(
            long id,
            String code,
            String name
    ) {}

    private record AccountCheck(long id, AccountRole role) {}

    private static final String CATEGORY_SELECT = """
            SELECT id, code, name, description,
                   default_useful_life_months,
                   depreciation_method,
                   asset_account_id, fund_account_id,
                   expense_account_id, gain_account_id,
                   loss_account_id, active
            FROM fixed_asset_category
            WHERE tenant_id=? AND company_id=?
            """;

    public FixedAssetCategoryService(
            JdbcTemplate jdbc,
            TenantContext tenantContext,
            CompanyContext companyContext) {

        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true)
    public List<Category> list() {

        Scope s = scope();

        return jdbc.query(
                CATEGORY_SELECT + " ORDER BY code, id",
                this::mapCategory,
                s.tenant(), s.company());
    }

    @Transactional(readOnly = true)
    public List<Category> listActive() {

        Scope s = scope();

        return jdbc.query(
                CATEGORY_SELECT + " AND active=1 ORDER BY code, id",
                this::mapCategory,
                s.tenant(), s.company());
    }

    @Transactional(readOnly = true)
    public Category find(long id) {

        return requireCategory(scope(), id, false);
    }

    @Transactional(readOnly = true)
    public Category requireActive(long id) {

        Category category = requireCategory(scope(), id, false);

        if (!category.active()) {
            throw new BusinessException(
                    "La categoria cespite non è attiva.");
        }

        return category;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Category requireForCapitalization(long id) {

        Scope s = scope();

        lockCompany(s);

        Category c = requireCategory(s, id, true);

        if (!c.active()) {
            throw new BusinessException(
                    "La categoria cespite non è attiva.");
        }

        validateAccounts(s, toInput(c));

        return c;
    }

    @Transactional(readOnly = true)
    public List<AccountOption> listAccounts(AccountRole role) {

        if (role == null) {
            throw new BusinessException(
                    "Ruolo contabile non valido.");
        }

        Scope s = scope();

        return jdbc.query("""
                SELECT id, code, name
                FROM account
                WHERE tenant_id=? AND company_id=?
                  AND account_type=? AND nature=?
                  AND active=1 AND leaf_account=1
                ORDER BY code, id
                """,
                (rs, row) -> new AccountOption(
                        rs.getLong("id"),
                        rs.getString("code"),
                        rs.getString("name")),
                s.tenant(), s.company(),
                role.type, role.nature);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long create(CategoryInput input) {

        Scope s = scope();
        CategoryInput d = normalize(input);

        lockCompany(s);
        checkUniqueCode(s, d.code(), null);
        validateAccounts(s, d);

        int inserted = jdbc.update("""
                INSERT INTO fixed_asset_category (
                    tenant_id, company_id, code, name, description,
                    default_useful_life_months, depreciation_method,
                    asset_account_id, fund_account_id,
                    expense_account_id, gain_account_id,
                    loss_account_id, active
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)
                """,
                s.tenant(), s.company(),
                d.code(), d.name(), d.description(),
                d.defaultUsefulLifeMonths(),
                d.depreciationMethod(),
                d.assetAccountId(), d.fundAccountId(),
                d.expenseAccountId(), d.gainAccountId(),
                d.lossAccountId());

        if (inserted != 1) {
            throw new BusinessException(
                    "Creazione categoria cespite non riuscita.");
        }

        return jdbc.queryForObject("""
                SELECT id FROM fixed_asset_category
                WHERE tenant_id=? AND company_id=? AND code=?
                """,
                Long.class,
                s.tenant(), s.company(), d.code());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void update(long id, CategoryInput input) {

        Scope s = scope();
        CategoryInput d = normalize(input);

        lockCompany(s);
        requireCategory(s, id, true);

        checkUniqueCode(s, d.code(), id);
        validateAccounts(s, d);

        jdbc.update("""
                UPDATE fixed_asset_category
                SET code=?, name=?, description=?,
                    default_useful_life_months=?,
                    depreciation_method=?,
                    asset_account_id=?, fund_account_id=?,
                    expense_account_id=?, gain_account_id=?,
                    loss_account_id=?
                WHERE tenant_id=? AND company_id=? AND id=?
                """,
                d.code(), d.name(), d.description(),
                d.defaultUsefulLifeMonths(),
                d.depreciationMethod(),
                d.assetAccountId(), d.fundAccountId(),
                d.expenseAccountId(), d.gainAccountId(),
                d.lossAccountId(),
                s.tenant(), s.company(), id);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setActive(long id, boolean active) {

        Scope s = scope();

        lockCompany(s);

        Category c = requireCategory(s, id, true);

        if (active) {
            validateAccounts(s, toInput(c));
        }

        if (c.active() == active) {
            return;
        }

        jdbc.update("""
                UPDATE fixed_asset_category SET active=?
                WHERE tenant_id=? AND company_id=? AND id=?
                """,
                active, s.tenant(), s.company(), id);
    }

    private Category requireCategory(
            Scope s, long id, boolean lock) {

        if (id <= 0) {
            throw new BusinessException(
                    "Identificativo categoria non valido.");
        }

        return jdbc.query(
                CATEGORY_SELECT + " AND id=?"
                        + (lock ? " FOR UPDATE" : ""),
                this::mapCategory,
                s.tenant(), s.company(), id)
                .stream().findFirst().orElseThrow(
                        () -> new BusinessException(
                                "Categoria cespite non disponibile "
                                + "nella società selezionata."));
    }

    private void checkUniqueCode(
            Scope s, String code, Long excludedId) {

        String sql = """
                SELECT COUNT(*) FROM fixed_asset_category
                WHERE tenant_id=? AND company_id=? AND code=?
                """;

        Long count = excludedId == null
                ? jdbc.queryForObject(
                        sql, Long.class,
                        s.tenant(), s.company(), code)
                : jdbc.queryForObject(
                        sql + " AND id<>?", Long.class,
                        s.tenant(), s.company(),
                        code, excludedId);

        if (count != null && count > 0) {
            throw new BusinessException(
                    "Il codice categoria è già utilizzato.");
        }
    }

    private void validateAccounts(Scope s, CategoryInput d) {

        var accounts = List.of(
                new AccountCheck(
                        d.assetAccountId(), AccountRole.ASSET),
                new AccountCheck(
                        d.fundAccountId(), AccountRole.FUND),
                new AccountCheck(
                        d.expenseAccountId(), AccountRole.EXPENSE),
                new AccountCheck(
                        d.gainAccountId(), AccountRole.GAIN),
                new AccountCheck(
                        d.lossAccountId(), AccountRole.LOSS));

        var ids = new HashSet<Long>();

        for (AccountCheck account : accounts) {

            if (account.id() <= 0) {
                throw new BusinessException(
                        "Tutti i conti devono essere configurati.");
            }

            if (!ids.add(account.id())) {
                throw new BusinessException(
                        "I cinque conti devono essere distinti.");
            }
        }

        var ordered = accounts.stream()
                .sorted(Comparator.comparingLong(AccountCheck::id))
                .toList();

        for (AccountCheck account : ordered) {

            AccountRole role = account.role();

            var matches = jdbc.queryForList("""
                    SELECT id FROM account
                    WHERE tenant_id=? AND company_id=? AND id=?
                      AND account_type=? AND nature=?
                      AND active=1 AND leaf_account=1
                    FOR UPDATE
                    """,
                    Long.class,
                    s.tenant(), s.company(),
                    account.id(), role.type, role.nature);

            if (matches.size() != 1) {
                throw new BusinessException(
                        "Conto non valido per il ruolo " + role.name());
            }
        }
    }

    private void lockCompany(Scope s) {

        var companies = jdbc.queryForList("""
                SELECT id FROM company
                WHERE tenant_id=? AND id=?
                FOR UPDATE
                """,
                Long.class, s.tenant(), s.company());

        if (companies.size() != 1) {
            throw new BusinessException(
                    "Società non disponibile.");
        }
    }

    private CategoryInput normalize(CategoryInput input) {

        if (input == null) {
            throw new BusinessException(
                    "Dati categoria mancanti.");
        }

        String code = input.code() == null ? ""
                : input.code().strip().toUpperCase(Locale.ROOT);

        String name = input.name() == null ? ""
                : input.name().strip();

        String description = input.description() == null ? null
                : input.description().strip();

        if (description != null && description.isBlank()) {
            description = null;
        }

        if (code.isBlank() || code.length() > 30) {
            throw new BusinessException(
                    "Il codice deve contenere da 1 a 30 caratteri.");
        }

        if (name.isBlank() || name.length() > 180) {
            throw new BusinessException(
                    "La denominazione deve contenere "
                    + "da 1 a 180 caratteri.");
        }

        if (description != null && description.length() > 500) {
            throw new BusinessException(
                    "La descrizione non può superare 500 caratteri.");
        }

        int life = input.defaultUsefulLifeMonths();

        if (life < 1 || life > 600) {
            throw new BusinessException(
                    "La vita utile deve essere tra 1 e 600 mesi.");
        }

        String method = input.depreciationMethod() == null
                ? STRAIGHT_LINE
                : input.depreciationMethod()
                        .strip().toUpperCase(Locale.ROOT);

        if (!STRAIGHT_LINE.equals(method)) {
            throw new BusinessException(
                    "Metodo di ammortamento non supportato.");
        }

        return new CategoryInput(
                code, name, description, life, method,
                input.assetAccountId(), input.fundAccountId(),
                input.expenseAccountId(), input.gainAccountId(),
                input.lossAccountId());
    }

    private CategoryInput toInput(Category c) {

        return new CategoryInput(
                c.code(), c.name(), c.description(),
                c.defaultUsefulLifeMonths(),
                c.depreciationMethod(),
                c.assetAccountId(), c.fundAccountId(),
                c.expenseAccountId(), c.gainAccountId(),
                c.lossAccountId());
    }

    private Category mapCategory(
            ResultSet rs, int row) throws SQLException {

        return new Category(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getInt("default_useful_life_months"),
                rs.getString("depreciation_method"),
                rs.getLong("asset_account_id"),
                rs.getLong("fund_account_id"),
                rs.getLong("expense_account_id"),
                rs.getLong("gain_account_id"),
                rs.getLong("loss_account_id"),
                rs.getBoolean("active"));
    }

    private Scope scope() {

        return new Scope(
                tenantContext.getCurrentTenantId(),
                companyContext.requireCurrentCompanyId());
    }
}
