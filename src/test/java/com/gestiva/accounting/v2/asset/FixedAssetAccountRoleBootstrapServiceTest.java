package com.gestiva.accounting.v2.asset;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FixedAssetAccountRoleBootstrapServiceTest {

    private static final Long TENANT = 2L;
    private static final Long COMPANY = 3L;

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private EntityManager entityManager;

    private FixedAssetAccountRoleBootstrapService service;

    @BeforeEach
    void setUp() {
        service = new FixedAssetAccountRoleBootstrapService(
                jdbc, entityManager);
    }

    private void validCompany() {
        when(jdbc.queryForList(
                contains("FROM company"),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY)))
                .thenReturn(List.of(COMPANY));
    }

    private void account(
            String code,
            String name,
            String type,
            String nature,
            List<Long> ids) {

        when(jdbc.queryForList(
                contains("FROM account"),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY),
                eq(code),
                eq(name),
                eq(type),
                eq(nature)))
                .thenReturn(ids);
    }

    private void assetAccount(List<Long> ids) {
        account("1500", "Immobilizzazioni materiali",
                "ASSET", "DEBIT", ids);
    }

    private void otherAccountsMissing() {

        account("1590",
                "Fondo ammortamento immobilizzazioni materiali",
                "ASSET", "CREDIT", List.of());

        account("4500",
                "Plusvalenze da cessione cespiti",
                "REVENUE", "CREDIT", List.of());

        account("5400",
                "Ammortamenti immobilizzazioni materiali",
                "COST", "DEBIT", List.of());

        account("5500",
                "Minusvalenze da dismissione cespiti",
                "COST", "DEBIT", List.of());
    }

    private void existingRole(
            long accountId,
            String role,
            List<Long> ids) {

        when(jdbc.queryForList(
                contains("FROM fixed_asset_account_role"),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY),
                eq(accountId),
                eq(role)))
                .thenReturn(ids);
    }

    private void insertRole(
            long accountId,
            String role,
            int result) {

        when(jdbc.update(
                contains("INSERT INTO fixed_asset_account_role"),
                eq(TENANT),
                eq(COMPANY),
                eq(accountId),
                eq(role)))
                .thenReturn(result);
    }

    @Test
    void rejectsInvalidIdentifiersBeforeAnyAccess() {

        assertThrows(IllegalArgumentException.class,
                () -> service.initializeStandardRoles(null, COMPANY));

        assertThrows(IllegalArgumentException.class,
                () -> service.initializeStandardRoles(TENANT, null));

        assertThrows(IllegalArgumentException.class,
                () -> service.initializeStandardRoles(0L, COMPANY));

        assertThrows(IllegalArgumentException.class,
                () -> service.initializeStandardRoles(TENANT, -1L));

        verifyNoInteractions(jdbc, entityManager);
    }

    @Test
    void flushesJpaBeforeCompanyLock() {

        when(jdbc.queryForList(
                contains("FROM company"),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY)))
                .thenReturn(List.of());

        assertThrows(IllegalArgumentException.class,
                () -> service.initializeStandardRoles(TENANT, COMPANY));

        var order = inOrder(entityManager, jdbc);

        order.verify(entityManager).flush();

        order.verify(jdbc).queryForList(
                contains("FOR UPDATE"),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY));

        verifyNoMoreInteractions(jdbc);
    }

    @Test
    void initializesExactlyFiveStandardRoles() {

        validCompany();

        assetAccount(List.of(101L));

        account("1590",
                "Fondo ammortamento immobilizzazioni materiali",
                "ASSET", "CREDIT", List.of(102L));

        account("4500",
                "Plusvalenze da cessione cespiti",
                "REVENUE", "CREDIT", List.of(103L));

        account("5400",
                "Ammortamenti immobilizzazioni materiali",
                "COST", "DEBIT", List.of(104L));

        account("5500",
                "Minusvalenze da dismissione cespiti",
                "COST", "DEBIT", List.of(105L));

        String[] roles = {
                "ASSET", "FUND", "GAIN", "EXPENSE", "LOSS"
        };

        for (int i = 0; i < roles.length; i++) {
            existingRole(101L + i, roles[i], List.of());
            insertRole(101L + i, roles[i], 1);
        }

        service.initializeStandardRoles(TENANT, COMPANY);

        for (int i = 0; i < roles.length; i++) {

            verify(jdbc).update(
                    contains("INSERT INTO fixed_asset_account_role"),
                    eq(TENANT),
                    eq(COMPANY),
                    eq(101L + i),
                    eq(roles[i]));
        }

        verify(jdbc, times(5)).update(
                anyString(),
                anyLong(),
                anyLong(),
                anyLong(),
                anyString());
    }

    @Test
    void skipsMissingOrNonConformingAccounts() {

        validCompany();
        assetAccount(List.of());
        otherAccountsMissing();

        service.initializeStandardRoles(TENANT, COMPANY);

        verify(jdbc, never()).update(
                anyString(),
                any(Object[].class));

        verify(jdbc, times(5)).queryForList(
                argThat(sql ->
                        sql.contains("FROM account")
                        && sql.contains("tenant_id = ?")
                        && sql.contains("company_id = ?")
                        && sql.contains("BINARY name = BINARY ?")
                        && sql.contains("account_type = ?")
                        && sql.contains("nature = ?")
                        && sql.contains("system_account = 1")
                        && sql.contains("active = 1")
                        && sql.contains("leaf_account = 1")),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY),
                anyString(),
                anyString(),
                anyString(),
                anyString());
    }

    @Test
    void preservesExistingAuthorizationRegardlessOfActiveState() {

        validCompany();
        assetAccount(List.of(101L));
        otherAccountsMissing();

        existingRole(101L, "ASSET", List.of(901L));

        service.initializeStandardRoles(TENANT, COMPANY);

        verify(jdbc).queryForList(
                argThat(sql ->
                        sql.contains("FROM fixed_asset_account_role")
                        && !sql.contains("active =")),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY),
                eq(101L),
                eq("ASSET"));

        verify(jdbc, never()).update(
                anyString(),
                any(Object[].class));
    }

    @Test
    void rejectsAmbiguousStandardAccount() {

        validCompany();
        assetAccount(List.of(101L, 102L));

        assertThrows(IllegalStateException.class,
                () -> service.initializeStandardRoles(TENANT, COMPANY));

        verify(jdbc, never()).update(
                anyString(),
                any(Object[].class));
    }

    @Test
    void propagatesUnexpectedInsertResult() {

        validCompany();
        assetAccount(List.of(101L));

        existingRole(101L, "ASSET", List.of());
        insertRole(101L, "ASSET", 0);

        assertThrows(IllegalStateException.class,
                () -> service.initializeStandardRoles(TENANT, COMPANY));

        verify(jdbc).update(
                contains("INSERT INTO fixed_asset_account_role"),
                eq(TENANT),
                eq(COMPANY),
                eq(101L),
                eq("ASSET"));
    }

    @Test
    void repeatedInitializationDoesNotInsertDuplicate() {

        validCompany();
        assetAccount(List.of(101L));
        otherAccountsMissing();

        when(jdbc.queryForList(
                contains("FROM fixed_asset_account_role"),
                eq(Long.class),
                eq(TENANT),
                eq(COMPANY),
                eq(101L),
                eq("ASSET")))
                .thenReturn(List.of(), List.of(901L));

        insertRole(101L, "ASSET", 1);

        service.initializeStandardRoles(TENANT, COMPANY);
        service.initializeStandardRoles(TENANT, COMPANY);

        verify(jdbc, times(1)).update(
                contains("INSERT INTO fixed_asset_account_role"),
                eq(TENANT),
                eq(COMPANY),
                eq(101L),
                eq("ASSET"));

        verify(entityManager, times(2)).flush();
    }
}
