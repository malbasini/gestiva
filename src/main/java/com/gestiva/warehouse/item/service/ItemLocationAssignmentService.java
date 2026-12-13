package com.gestiva.warehouse.item.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.service.InventoryLocationValidationService;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ItemLocationAssignmentService {
    private final JdbcTemplate jdbc;
    private final ItemRepository items;
    private final WarehouseRepository warehouses;
    private final InventoryLocationValidationService validation;

    public ItemLocationAssignmentService(JdbcTemplate jdbc, ItemRepository items, WarehouseRepository warehouses,
                                         InventoryLocationValidationService validation) {
        this.jdbc = jdbc;
        this.items = items;
        this.warehouses = warehouses;
        this.validation = validation;
    }

    public List<LocationChoice> choices(Long tenantId, Long companyId, Long itemId) {
        return jdbc.query("""
                SELECT loc.id, w.id AS warehouse_id, w.code AS warehouse_code,
                       loc.code, loc.name, a.item_id IS NOT NULL AS assigned,
                       w.active AND loc.active AS selectable
                FROM warehouse_location loc
                JOIN warehouse w ON w.id = loc.warehouse_id AND w.tenant_id = loc.tenant_id
                JOIN item i ON i.id = ? AND i.tenant_id = w.tenant_id AND i.item_type = 'PRODUCT'
                LEFT JOIN item_location_assignment a ON a.location_id = loc.id AND a.item_id = i.id
                WHERE w.tenant_id = ? AND w.company_id = ?
                  AND ((w.active AND loc.active) OR a.item_id IS NOT NULL)
                ORDER BY w.code, loc.code
                """, (row, index) -> new LocationChoice(row.getLong("id"), row.getLong("warehouse_id"),
                row.getString("warehouse_code"), row.getString("code"), row.getString("name"),
                row.getBoolean("assigned"), row.getBoolean("selectable")), itemId, tenantId, companyId);
    }

    @Transactional
    public void add(Long tenantId, Long companyId, Long itemId, Long locationId) {

        if (items.findByTenantIdAndId(tenantId, itemId).filter(item -> item.isTrackStock()).isEmpty()) {
            throw new BusinessException("Seleziona un prodotto di magazzino.");
        }
        Long warehouseId = lockLocationWarehouse(tenantId, companyId, locationId);
        Boolean hasItem = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM inventory_layer l
                    WHERE l.tenant_id = ? AND l.company_id = ? AND l.warehouse_id = ?
                      AND l.item_id = ? AND l.location_id = ? AND l.remaining_qty > 0
                )
                """, Boolean.class, tenantId, companyId, warehouseId, itemId, locationId);
        if (Boolean.TRUE.equals(hasItem)) {
            throw new BusinessException("L’articolo é presente in questa ubicazione. "
                    + "Non è possibile aggiungere l’associazione.");
        }
        validation.validate(tenantId, companyId, warehouseId, locationId);
        jdbc.update("""
                INSERT INTO item_location_assignment (item_id, location_id) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE location_id = location_id
                """, itemId, locationId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void remove(Long tenantId, Long companyId, Long itemId, Long locationId) {
        Long warehouseId = lockLocationWarehouse(tenantId, companyId, locationId);
        Boolean hasStock = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM inventory_layer l
                    JOIN item_location_assignment a ON a.item_id = l.item_id AND a.location_id = l.location_id
                    WHERE l.tenant_id = ? AND l.company_id = ? AND l.warehouse_id = ?
                      AND l.item_id = ? AND l.location_id = ? AND l.remaining_qty > 0
                )
                """, Boolean.class, tenantId, companyId, warehouseId, itemId, locationId);
        if (Boolean.TRUE.equals(hasStock)) {
            throw new BusinessException("L’articolo ha ancora giacenza in questa ubicazione. "
                    + "Trasferisci o scarica la giacenza prima di rimuovere l’associazione.");
        }

        jdbc.update("""
                DELETE a FROM item_location_assignment a
                JOIN item i ON i.id = a.item_id
                JOIN warehouse_location loc ON loc.id = a.location_id AND loc.tenant_id = i.tenant_id
                JOIN warehouse w ON w.id = loc.warehouse_id AND w.tenant_id = loc.tenant_id
                WHERE w.tenant_id = ? AND w.company_id = ? AND a.item_id = ? AND a.location_id = ?
                """, tenantId, companyId, itemId, locationId);
    }

    private Long lockLocationWarehouse(Long tenantId, Long companyId, Long locationId) {
        Long warehouseId = jdbc.query("""
                SELECT w.id FROM warehouse w
                JOIN warehouse_location loc ON loc.warehouse_id = w.id AND loc.tenant_id = w.tenant_id
                WHERE w.tenant_id = ? AND w.company_id = ? AND loc.id = ?
                """, (row, index) -> row.getLong(1), tenantId, companyId, locationId)
                .stream().findFirst().orElseThrow(() -> new BusinessException("Ubicazione non disponibile."));

        warehouses.findByTenantAndCompanyAndIdForUpdate(tenantId, companyId, warehouseId)
                .orElseThrow(() -> new BusinessException("Magazzino non disponibile."));
        return warehouseId;
    }

    public record LocationChoice(Long id, Long warehouseId, String warehouseCode, String code,
                                 String name, boolean assigned, boolean selectable) {}
}
