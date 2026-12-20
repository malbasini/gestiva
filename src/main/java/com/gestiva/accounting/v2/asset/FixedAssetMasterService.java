
package com.gestiva.accounting.v2.asset;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixedAssetMasterService {

    private static final int PAGE_SIZE = 25;

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public FixedAssetMasterService(
            JdbcTemplate jdbc,
            TenantContext tenantContext,
            CompanyContext companyContext) {

        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    private record Scope(long tenant, long company) {}

    public enum MasterStatus {
        ALL,
        COMPLETE,
        MISSING
    }

    public record Filter(
            String query,
            Long categoryId,
            MasterStatus masterStatus) {}

    public record ListItem(
            long assetId,
            String assetCode,
            String displayName,
            Long categoryId,
            String categoryCode,
            String categoryName,
            String inventoryNumber,
            String serialNumber,
            String siteName,
            BigDecimal acquisitionCost,
            LocalDate inServiceDate,
            boolean masterPresent) {}

    public record Page(
            List<ListItem> items,
            int pageIndex,
            boolean hasNext,
            Filter filter) {}

    public record Master(
            long assetId,
            String assetCode,
            String displayName,
            String accountingDescription,
            Long categoryId,
            String categoryCode,
            String categoryName,
            BigDecimal acquisitionCost,
            LocalDate acquisitionDate,
            LocalDate inServiceDate,
            int usefulLifeMonths,
            String depreciationMethod,
            Long invoiceId,
            String invoiceNumber,
            String originType, java.time.LocalDate originAcquisitionDate, String documentReference, String acquisitionReason,
            long capitalizationEntryId,
            String inventoryNumber,
            String serialNumber,
            String manufacturer,
            String model,
            String siteName,
            String physicalLocation,
            String costCenter,
            String custodian,
            String notes,
            Long versionNo,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            boolean masterPresent) {}

    public record MasterInput(
            String displayName,
            String inventoryNumber,
            String serialNumber,
            String manufacturer,
            String model,
            String siteName,
            String physicalLocation,
            String costCenter,
            String custodian,
            String notes) {}

    private static final String BASE_FROM = """
        FROM fixed_asset a
        LEFT JOIN fixed_asset_master m
            ON m.asset_id=a.id
           AND m.tenant_id=a.tenant_id
           AND m.company_id=a.company_id
        LEFT JOIN fixed_asset_category c
            ON c.id=a.category_id
           AND c.tenant_id=a.tenant_id
           AND c.company_id=a.company_id
        WHERE a.tenant_id=? AND a.company_id=?
        """;

    private static final String DETAIL_SELECT = """
        SELECT
            a.id AS asset_id,
            m.asset_code,
            COALESCE(m.display_name,a.description)
                AS display_name,
            a.description AS accounting_description,
            a.category_id,
            c.code AS category_code,
            c.name AS category_name,
            a.acquisition_cost,
            CASE
                WHEN a.origin_type = 'SUPPLIER_INVOICE'
                    THEN i.invoice_date
                WHEN a.origin_type IN (
                    'DIRECT_ACQUISITION', 'OPENING_BALANCE'
                )
                    THEN ao.acquisition_date
                ELSE NULL
            END AS acquisition_date,
            a.in_service_date,
            a.useful_life_months,
            a.depreciation_method,
            a.origin_type, ao.acquisition_date AS origin_date, ao.document_reference AS origin_document, ao.reason AS origin_reason,
            i.id AS invoice_id,
            i.invoice_number,
            a.capitalization_entry_id,
            m.inventory_number,
            m.serial_number,
            m.manufacturer,
            m.model,
            m.site_name,
            m.physical_location,
            m.cost_center,
            m.custodian,
            m.notes,
            m.version_no,
            m.created_at,
            m.updated_at,
            (m.asset_id IS NOT NULL) AS master_present
        FROM fixed_asset a
        LEFT JOIN fixed_asset_master m
            ON m.asset_id=a.id
           AND m.tenant_id=a.tenant_id
           AND m.company_id=a.company_id
        LEFT JOIN fixed_asset_category c
            ON c.id=a.category_id
           AND c.tenant_id=a.tenant_id
           AND c.company_id=a.company_id
        LEFT JOIN fixed_asset_origin ao ON ao.asset_id=a.id
                 AND ao.tenant_id=a.tenant_id AND ao.company_id=a.company_id
                 AND a.origin_type IN (
                      'DIRECT_ACQUISITION', 'OPENING_BALANCE'
                  )
        LEFT JOIN supplier_invoice_line l
            ON l.id=a.invoice_line_id
           AND l.tenant_id=a.tenant_id
        LEFT JOIN supplier_invoice i
            ON i.id=l.supplier_invoice_id
           AND i.tenant_id=a.tenant_id
           AND i.company_id=a.company_id
        WHERE a.tenant_id=? AND a.company_id=?
        """;

    // ==================================================
    // PAGINATED SEARCH
    // ==================================================

    @Transactional(readOnly = true)
    public Page search(int requestedPage, Filter input) {

        Scope s = scope();

        int page = Math.max(0, requestedPage);

        Filter filter = normalizeFilter(input);

        StringBuilder sql = new StringBuilder("""
            SELECT
                a.id AS asset_id,
                m.asset_code,
                COALESCE(m.display_name,a.description)
                    AS display_name,
                a.category_id,
                c.code AS category_code,
                c.name AS category_name,
                m.inventory_number,
                m.serial_number,
                m.site_name,
                a.acquisition_cost,
                a.in_service_date,
                (m.asset_id IS NOT NULL) AS master_present
            """);

        sql.append(BASE_FROM);

        List<Object> parameters = new ArrayList<>();

        parameters.add(s.tenant());
        parameters.add(s.company());

        if (filter.categoryId() != null) {

            sql.append(" AND a.category_id=?");

            parameters.add(filter.categoryId());
        }

        if (filter.masterStatus() == MasterStatus.COMPLETE) {

            sql.append(" AND m.asset_id IS NOT NULL");

        } else if (
                filter.masterStatus() == MasterStatus.MISSING) {

            sql.append(" AND m.asset_id IS NULL");
        }

        if (filter.query() != null) {

            String pattern =
                    "%" + escapeLike(filter.query()) + "%";

            sql.append("""
                 AND (
                    m.asset_code LIKE ? ESCAPE '!'
                    OR CONCAT('CES-',LPAD(
                        CAST(a.id AS CHAR),
                        GREATEST(
                            6,CHAR_LENGTH(CAST(a.id AS CHAR))
                        ),'0'
                    )) LIKE ? ESCAPE '!'
                    OR COALESCE(m.display_name,a.description)
                        LIKE ? ESCAPE '!'
                    OR m.inventory_number LIKE ? ESCAPE '!'
                    OR m.serial_number LIKE ? ESCAPE '!'
                    OR m.manufacturer LIKE ? ESCAPE '!'
                    OR m.model LIKE ? ESCAPE '!'
                 )
                """);

            for (int i=0; i<7; i++) {

                parameters.add(pattern);
            }
        }

        sql.append("""
             ORDER BY a.id DESC
             LIMIT ? OFFSET ?
            """);

        parameters.add(PAGE_SIZE + 1);

        parameters.add((long) page * PAGE_SIZE);

        List<ListItem> rows = jdbc.query(
                sql.toString(),
                this::mapListItem,
                parameters.toArray());

        boolean hasNext = rows.size() > PAGE_SIZE;

        List<ListItem> items = List.copyOf(
                rows.subList(
                    0, Math.min(rows.size(), PAGE_SIZE)));

        return new Page(items, page, hasNext, filter);
    }

    // ==================================================
    // MASTER DETAIL
    // ==================================================

    @Transactional(readOnly = true)
    public Master find(long assetId) {

        return requireMaster(scope(), assetId);
    }

    private Master requireMaster(Scope s, long assetId) {

        if (assetId <= 0) {

            throw new BusinessException(
                    "Identificativo cespite non valido.");
        }

        return jdbc.query(
                DETAIL_SELECT + " AND a.id=?",
                this::mapMaster,
                s.tenant(), s.company(), assetId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "Cespite non disponibile "
                        + "nella società selezionata."));
    }

    // ==================================================
    // CREATE OR UPDATE ADMINISTRATIVE MASTER
    // ==================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Master save(
            long assetId,
            Long expectedVersion,
            MasterInput submitted) {

        Scope s = scope();

        MasterInput input = normalize(submitted);

        // Always serialize operations for the same asset.
        lockAsset(s, assetId);

        Master existing = requireMaster(s, assetId);

        if (!existing.masterPresent()) {

            if (expectedVersion != null) {

                throw staleVersion();
            }

            // Serialize new company-scoped inventory
            // assignments, including concurrent assets.
            lockCompany(s);

            checkInventoryNumber(
                    s, assetId, input.inventoryNumber());

            int inserted = jdbc.update("""
                INSERT INTO fixed_asset_master (
                    asset_id,tenant_id,company_id,
                    asset_code,display_name,
                    inventory_number,serial_number,
                    manufacturer,model,
                    site_name,physical_location,
                    cost_center,custodian,notes,
                    version_no
                )
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,0)
                """,
                assetId,
                s.tenant(),
                s.company(),
                codeFor(assetId),
                input.displayName(),
                input.inventoryNumber(),
                input.serialNumber(),
                input.manufacturer(),
                input.model(),
                input.siteName(),
                input.physicalLocation(),
                input.costCenter(),
                input.custodian(),
                input.notes());

            if (inserted != 1) {

                throw new IllegalStateException(
                        "Creazione anagrafica non completata.");
            }

        } else {

            if (expectedVersion == null
                    || !expectedVersion.equals(
                            existing.versionNo())) {

                throw staleVersion();
            }

            lockCompany(s);

            checkInventoryNumber(
                    s, assetId, input.inventoryNumber());

            if (!sameInput(existing, input)) {

                int updated = jdbc.update("""
                    UPDATE fixed_asset_master
                    SET display_name=?,
                        inventory_number=?,
                        serial_number=?,
                        manufacturer=?,
                        model=?,
                        site_name=?,
                        physical_location=?,
                        cost_center=?,
                        custodian=?,
                        notes=?,
                        version_no=version_no+1
                    WHERE asset_id=?
                      AND tenant_id=?
                      AND company_id=?
                      AND version_no=?
                    """,
                    input.displayName(),
                    input.inventoryNumber(),
                    input.serialNumber(),
                    input.manufacturer(),
                    input.model(),
                    input.siteName(),
                    input.physicalLocation(),
                    input.costCenter(),
                    input.custodian(),
                    input.notes(),
                    assetId,
                    s.tenant(),
                    s.company(),
                    expectedVersion);

                if (updated != 1) {

                    throw staleVersion();
                }
            }
        }

        return requireMaster(s, assetId);
    }

    private void lockAsset(Scope s, long assetId) {

        if (assetId <= 0) {

            throw new BusinessException(
                    "Identificativo cespite non valido.");
        }

        List<Long> rows = jdbc.queryForList("""
            SELECT id FROM fixed_asset
            WHERE tenant_id=? AND company_id=? AND id=?
            FOR UPDATE
            """,
            Long.class,
            s.tenant(), s.company(), assetId);

        if (rows.size() != 1) {

            throw new BusinessException(
                    "Cespite non disponibile "
                    + "nella società selezionata.");
        }
    }

    private void lockCompany(Scope s) {

        List<Long> rows = jdbc.queryForList("""
            SELECT id FROM company
            WHERE tenant_id=? AND id=?
            FOR UPDATE
            """,
            Long.class,
            s.tenant(), s.company());

        if (rows.size() != 1) {

            throw new BusinessException(
                    "Società non disponibile.");
        }
    }

    private void checkInventoryNumber(
            Scope s,
            long assetId,
            String inventoryNumber) {

        if (inventoryNumber == null) {
            return;
        }

        Long duplicates = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM fixed_asset_master
            WHERE tenant_id=? AND company_id=?
              AND inventory_number=?
              AND asset_id<>?
            """,
            Long.class,
            s.tenant(), s.company(),
            inventoryNumber, assetId);

        if (duplicates != null && duplicates > 0) {

            throw new BusinessException(
                    "Numero inventario già assegnato "
                    + "a un altro cespite della società.");
        }
    }

    private static BusinessException staleVersion() {

        return new BusinessException(
                "L'anagrafica è stata modificata "
                + "da un altro operatore. "
                + "Ricarica la scheda prima di salvare.");
    }

    // ==================================================
    // VALIDATION
    // ==================================================

    private static Filter normalizeFilter(Filter input) {

        if (input == null) {

            return new Filter(
                    null,null,MasterStatus.ALL);
        }

        if (input.categoryId() != null
                && input.categoryId() <= 0) {

            throw new BusinessException(
                    "Categoria non valida.");
        }

        return new Filter(
                optional(input.query(),180,"Ricerca"),
                input.categoryId(),
                input.masterStatus() == null
                    ? MasterStatus.ALL
                    : input.masterStatus());
    }

    private static MasterInput normalize(
            MasterInput input) {

        if (input == null) {

            throw new BusinessException(
                    "Dati anagrafici mancanti.");
        }

        return new MasterInput(
                required(
                    input.displayName(),180,
                    "Denominazione"),
                optional(
                    input.inventoryNumber(),80,
                    "Numero inventario"),
                optional(
                    input.serialNumber(),100,
                    "Matricola"),
                optional(
                    input.manufacturer(),100,
                    "Marca"),
                optional(
                    input.model(),100,
                    "Modello"),
                optional(
                    input.siteName(),150,
                    "Sede"),
                optional(
                    input.physicalLocation(),150,
                    "Ubicazione"),
                optional(
                    input.costCenter(),100,
                    "Centro di costo"),
                optional(
                    input.custodian(),150,
                    "Assegnatario"),
                optional(
                    input.notes(),2000,
                    "Note"));
    }

    private static String optional(
            String value,
            int maxLength,
            String label) {

        if (value == null) {
            return null;
        }

        String normalized = value.strip();

        if (normalized.isEmpty()) {
            return null;
        }

        if (normalized.length() > maxLength) {

            throw new BusinessException(
                    label + ": massimo "
                    + maxLength + " caratteri.");
        }

        return normalized;
    }

    private static String required(
            String value,
            int maxLength,
            String label) {

        String result = optional(
                value,maxLength,label);

        if (result == null) {

            throw new BusinessException(
                    label + " obbligatoria.");
        }

        return result;
    }

    private static boolean sameInput(
            Master master,
            MasterInput input) {

        return new MasterInput(
                master.displayName(),
                master.inventoryNumber(),
                master.serialNumber(),
                master.manufacturer(),
                master.model(),
                master.siteName(),
                master.physicalLocation(),
                master.costCenter(),
                master.custodian(),
                master.notes()).equals(input);
    }

    private static String escapeLike(String value) {

        return value.replace("!","!!")
                    .replace("%","!%")
                    .replace("_","!_");
    }

    private static String codeFor(long assetId) {

        return String.format(
                Locale.ROOT,
                "CES-%06d",
                assetId);
    }

    // ==================================================
    // JDBC MAPPING
    // ==================================================

    private ListItem mapListItem(
            ResultSet rs, int row) throws SQLException {

        long id = rs.getLong("asset_id");

        boolean present = rs.getBoolean("master_present");

        return new ListItem(
                id,
                present
                    ? rs.getString("asset_code")
                    : codeFor(id),
                rs.getString("display_name"),
                rs.getObject("category_id",Long.class),
                rs.getString("category_code"),
                rs.getString("category_name"),
                rs.getString("inventory_number"),
                rs.getString("serial_number"),
                rs.getString("site_name"),
                rs.getBigDecimal("acquisition_cost"),
                rs.getObject(
                    "in_service_date",LocalDate.class),
                present);
    }

    private Master mapMaster(
            ResultSet rs, int row) throws SQLException {

        long id = rs.getLong("asset_id");

        boolean present = rs.getBoolean("master_present");

        return new Master(
                id,
                present
                    ? rs.getString("asset_code")
                    : codeFor(id),
                rs.getString("display_name"),
                rs.getString("accounting_description"),
                rs.getObject("category_id",Long.class),
                rs.getString("category_code"),
                rs.getString("category_name"),
                rs.getBigDecimal("acquisition_cost"),
                rs.getObject(
                    "acquisition_date",LocalDate.class),
                rs.getObject(
                    "in_service_date",LocalDate.class),
                rs.getInt("useful_life_months"),
                rs.getString("depreciation_method"),
                rs.getObject("invoice_id",Long.class),
                rs.getString("invoice_number"),
                rs.getString("origin_type"), rs.getObject("origin_date", java.time.LocalDate.class), rs.getString("origin_document"), rs.getString("origin_reason"),
                rs.getLong("capitalization_entry_id"),
                rs.getString("inventory_number"),
                rs.getString("serial_number"),
                rs.getString("manufacturer"),
                rs.getString("model"),
                rs.getString("site_name"),
                rs.getString("physical_location"),
                rs.getString("cost_center"),
                rs.getString("custodian"),
                rs.getString("notes"),
                rs.getObject("version_no",Long.class),
                rs.getObject(
                    "created_at",LocalDateTime.class),
                rs.getObject(
                    "updated_at",LocalDateTime.class),
                present);
    }

    private Scope scope() {

        return new Scope(
                tenantContext.getCurrentTenantId(),
                companyContext.requireCurrentCompanyId());
    }
}
