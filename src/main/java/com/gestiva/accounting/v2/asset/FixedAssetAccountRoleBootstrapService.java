package com.gestiva.accounting.v2.asset;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixedAssetAccountRoleBootstrapService {

    private final JdbcTemplate jdbc;
    private final EntityManager entityManager;

    public FixedAssetAccountRoleBootstrapService(
            JdbcTemplate jdbc,
            EntityManager entityManager) {

        this.jdbc = jdbc;
        this.entityManager = entityManager;
    }

    /**
     * Initializes standard fixed asset accounting roles.
     *
     * Must participate in the company bootstrap transaction.
     * Existing authorizations, including disabled ones,
     * are never updated or deleted.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void initializeStandardRoles(
            Long tenantId,
            Long companyId) {

        if (tenantId == null || tenantId <= 0
                || companyId == null || companyId <= 0) {

            throw new IllegalArgumentException(
                    "Tenant e società sono obbligatori.");
        }

        // Make newly persisted JPA accounts visible to JDBC.
        entityManager.flush();

        // Serialize initialization with role administration.
        var companies = jdbc.queryForList("""
                SELECT id
                FROM company
                WHERE tenant_id = ?
                  AND id = ?
                FOR UPDATE
                """,
                Long.class,
                tenantId,
                companyId);

        if (companies.size() != 1) {

            throw new IllegalArgumentException(
                    "Società non trovata per il tenant indicato.");
        }

        initializeRole(
                tenantId, companyId,
                "1500",
                "Immobilizzazioni materiali",
                "ASSET", "DEBIT", "ASSET");

        initializeRole(
                tenantId, companyId,
                "1590",
                "Fondo ammortamento immobilizzazioni materiali",
                "ASSET", "CREDIT", "FUND");

        initializeRole(
                tenantId, companyId,
                "4500",
                "Plusvalenze da cessione cespiti",
                "REVENUE", "CREDIT", "GAIN");

        initializeRole(
                tenantId, companyId,
                "5400",
                "Ammortamenti immobilizzazioni materiali",
                "COST", "DEBIT", "EXPENSE");

        initializeRole(
                tenantId, companyId,
                "5500",
                "Minusvalenze da dismissione cespiti",
                "COST", "DEBIT", "LOSS");
    }

    private void initializeRole(
            Long tenantId,
            Long companyId,
            String code,
            String name,
            String accountType,
            String nature,
            String role) {

        var accounts = jdbc.queryForList("""
                SELECT id
                FROM account
                WHERE tenant_id = ?
                  AND company_id = ?
                  AND code = ?
                  AND BINARY name = BINARY ?
                  AND account_type = ?
                  AND nature = ?
                  AND system_account = 1
                  AND active = 1
                  AND leaf_account = 1
                FOR UPDATE
                """,
                Long.class,
                tenantId,
                companyId,
                code,
                name,
                accountType,
                nature);

        if (accounts.isEmpty()) {
            return;
        }

        if (accounts.size() != 1) {

            throw new IllegalStateException(
                    "Conto standard non univoco: " + code);
        }

        long accountId = accounts.getFirst();

        var existing = jdbc.queryForList("""
                SELECT id
                FROM fixed_asset_account_role
                WHERE tenant_id = ?
                  AND company_id = ?
                  AND account_id = ?
                  AND account_role = ?
                FOR UPDATE
                """,
                Long.class,
                tenantId,
                companyId,
                accountId,
                role);

        if (!existing.isEmpty()) {
            return;
        }

        int inserted = jdbc.update("""
                INSERT INTO fixed_asset_account_role (
                    tenant_id,
                    company_id,
                    account_id,
                    account_role,
                    active
                )
                VALUES (?, ?, ?, ?, b'1')
                """,
                tenantId,
                companyId,
                accountId,
                role);

        if (inserted != 1) {

            throw new IllegalStateException(
                    "Inizializzazione ruolo non riuscita: " + role);
        }
    }
}
