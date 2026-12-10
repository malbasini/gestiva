package com.gestiva.warehouse.inventory.movement.controller;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.security.tenant.repository.TenantRepository;
import com.gestiva.warehouse.location.service.WarehouseService;
import com.gestiva.warehouse.location.service.WarehouseLocationService;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Controller
@RequestMapping("/inventory/transfers")
@PreAuthorize("hasAnyRole('ADMIN','WAREHOUSE')")
public class InventoryLocationTransferAvailabilityController {

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;
    private final TenantRepository tenantRepository;
    private final WarehouseService warehouseService;
    private final WarehouseLocationService locationService;

    public InventoryLocationTransferAvailabilityController(
            JdbcTemplate jdbc,
            TenantContext tenantContext,
            CompanyContext companyContext,
            TenantRepository tenantRepository,
            WarehouseService warehouseService,
            WarehouseLocationService locationService) {

        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
        this.tenantRepository = tenantRepository;
        this.warehouseService = warehouseService;
        this.locationService = locationService;
    }

    public Map<String, String> availability(
            Long warehouseId, Long itemId, String sourceSelection) {
        return availability(warehouseId, itemId, sourceSelection, null);
    }

    @GetMapping("/lots")
    @ResponseBody
    @Transactional(readOnly = true)
    public LotOptions lots(@RequestParam Long itemId) {
        Long tenantId = requireProfessional();
        companyContext.requireCurrentCompanyId();
        String trackingType = jdbc.query("""
                SELECT tracking_type FROM item
                WHERE tenant_id = ? AND id = ? AND active = b'1' AND item_type = 'PRODUCT'
                """, rs -> rs.next() ? rs.getString(1) : null, tenantId, itemId);
        if (trackingType == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Articolo non disponibile.");
        }
        List<LotOption> choices = "LOT".equals(trackingType) ? jdbc.query("""
                SELECT id, lot_code, expiration_date FROM inventory_lot
                WHERE tenant_id = ? AND item_id = ? AND active = b'1'
                ORDER BY lot_code, id
                """, (rs, row) -> new LotOption(rs.getLong("id"), rs.getString("lot_code"),
                        rs.getObject("expiration_date", LocalDate.class)), tenantId, itemId)
                : List.of();
        return new LotOptions(trackingType, choices);
    }

    private Long requireProfessional() {
        Long tenantId = tenantContext.getCurrentTenantId();

        boolean professional = tenantId != null
                && tenantRepository.findById(tenantId)
                .map(t -> t.isSubscriptionActive()
                        && "PROFESSIONAL".equalsIgnoreCase(
                                t.getSubscriptionPlan()))
                .orElse(false);

        if (!professional) {
            throw new AccessDeniedException(
                    "Disponibilità FIFO riservata al piano Professional."
            );
        }
        return tenantId;
    }

    public record LotOption(long id, String code, LocalDate expirationDate) {}
    public record LotOptions(String trackingType, List<LotOption> lots) {}

    @GetMapping("/availability")
    @ResponseBody
    @Transactional(readOnly = true)
    public Map<String, String> availability(
            @RequestParam Long warehouseId,
            @RequestParam Long itemId,
            @RequestParam(name = "sourceLocationId", required = false)
            String sourceSelection,
            @RequestParam(required = false) Long lotId) {

        Long tenantId = requireProfessional();
        Long companyId = companyContext.requireCurrentCompanyId();

        if (warehouseId == null || warehouseId <= 0
                || itemId == null || itemId <= 0) {
            throw new ResponseStatusException(
                    BAD_REQUEST, "Selezione non valida."
            );
        }

        final Long sourceLocationId;

        try {
            sourceLocationId =
                    InventoryLocationTransferSourceSelection
                            .parse(sourceSelection);
        } catch (BusinessException ex) {
            throw new ResponseStatusException(
                    BAD_REQUEST, ex.getMessage(), ex
            );
        }

        boolean validWarehouse = warehouseService.findActive(
                tenantId, companyId
        ).stream().anyMatch(w ->
                warehouseId.equals(w.getId())
        );

        if (!validWarehouse) {
            throw new ResponseStatusException(
                    BAD_REQUEST,
                    "Magazzino non disponibile nella società attiva."
            );
        }

        if (lotId != null) {
            return lotAvailability(tenantId, companyId, warehouseId, itemId, sourceLocationId, lotId);
        }

        if (sourceLocationId == null) {
            return unlocatedAvailability(
                    tenantId, companyId, warehouseId, itemId
            );
        }

        boolean validLocation = locationService.findAll(
                tenantId, companyId, warehouseId
        ).stream().anyMatch(l ->
                l.isActive()
                        && sourceLocationId.equals(l.getId())
        );

        if (!validLocation) {
            throw new ResponseStatusException(
                    BAD_REQUEST,
                    "Ubicazione non disponibile nel magazzino."
            );
        }

        String sql = """
            SELECT COALESCE(SUM(l.remaining_qty), 0)
            FROM inventory_layer l
            JOIN warehouse w
              ON w.id = l.warehouse_id
             AND w.tenant_id = l.tenant_id
             AND w.company_id = l.company_id
            JOIN warehouse_location loc
              ON loc.id = l.location_id
             AND loc.warehouse_id = w.id
             AND loc.tenant_id = l.tenant_id
            JOIN item i
              ON i.id = l.item_id
             AND i.tenant_id = l.tenant_id
            WHERE l.tenant_id = ?
              AND l.company_id = ?
              AND l.warehouse_id = ?
              AND l.item_id = ?
              AND l.location_id = ?
              AND l.remaining_qty > 0
            """;

        BigDecimal available = jdbc.queryForObject(
                sql,
                BigDecimal.class,
                tenantId,
                companyId,
                warehouseId,
                itemId,
                sourceLocationId
        );

        if (available == null) {
            available = BigDecimal.ZERO;
        }

        return Map.of(
                "availableQty",
                available.toPlainString()
        );
    }

    private Map<String, String> lotAvailability(
            Long tenantId, Long companyId, Long warehouseId, Long itemId,
            Long sourceLocationId, Long lotId) {
        if (sourceLocationId != null && locationService.findAll(tenantId, companyId, warehouseId)
                .stream().noneMatch(location -> location.isActive()
                        && sourceLocationId.equals(location.getId()))) {
            throw new ResponseStatusException(BAD_REQUEST, "Ubicazione non disponibile nel magazzino.");
        }

        BigDecimal available = jdbc.query("""
                SELECT COALESCE((
                    SELECT SUM(l.remaining_qty)
                    FROM inventory_layer l
                    WHERE l.tenant_id = lot.tenant_id AND l.company_id = ?
                      AND l.warehouse_id = ? AND l.item_id = lot.item_id
                      AND l.lot_id = lot.id AND l.location_id <=> ?
                      AND l.closed = b'0' AND l.remaining_qty > 0
                ), 0)
                FROM inventory_lot lot
                JOIN item i ON i.id = lot.item_id AND i.tenant_id = lot.tenant_id
                WHERE lot.tenant_id = ? AND lot.item_id = ? AND lot.id = ?
                  AND lot.active = b'1' AND i.active = b'1' AND i.item_type = 'PRODUCT'
                  AND i.tracking_type = 'LOT'
                """, rs -> rs.next() ? rs.getBigDecimal(1) : null,
                companyId, warehouseId, sourceLocationId, tenantId, itemId, lotId);
        if (available == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Lotto non disponibile per l'articolo.");
        }
        return Map.of("availableQty", available.toPlainString());
    }

    /**
     * Disponibilita FIFO limitata esclusivamente ai layer
     * privi di ubicazione fisica.
     *
     * Il contesto tenant/company/warehouse e gia stato
     * verificato dall'endpoint chiamante.
     */
    private Map<String, String> unlocatedAvailability(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long itemId) {

        String sql = """
            SELECT COALESCE(SUM(l.remaining_qty), 0)
            FROM inventory_layer l
            JOIN warehouse w
              ON w.id = l.warehouse_id
             AND w.tenant_id = l.tenant_id
             AND w.company_id = l.company_id
            JOIN item i
              ON i.id = l.item_id
             AND i.tenant_id = l.tenant_id
            WHERE l.tenant_id = ?
              AND l.company_id = ?
              AND l.warehouse_id = ?
              AND l.item_id = ?
              AND l.location_id IS NULL
              AND l.closed = b'0'
              AND l.remaining_qty > 0
            """;

        BigDecimal available = jdbc.queryForObject(
                sql,
                BigDecimal.class,
                tenantId,
                companyId,
                warehouseId,
                itemId
        );

        if (available == null) {
            available = BigDecimal.ZERO;
        }

        return Map.of(
                "availableQty",
                available.toPlainString()
        );
    }
}
