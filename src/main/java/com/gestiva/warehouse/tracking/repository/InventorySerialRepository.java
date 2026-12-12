package com.gestiva.warehouse.tracking.repository;

import com.gestiva.warehouse.tracking.entity.InventorySerial;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InventorySerialRepository extends JpaRepository<InventorySerial, Long> {

    boolean existsByTenantIdAndItemId(Long tenantId, Long itemId);

    Optional<InventorySerial> findByTenantIdAndCompanyIdAndId(
            Long tenantId,
            Long companyId,
            Long id
    );

    Optional<InventorySerial> findByTenantIdAndCompanyIdAndItemIdAndId(
            Long tenantId,
            Long companyId,
            Long itemId,
            Long id
    );

    Optional<InventorySerial> findByTenantIdAndCompanyIdAndItemIdAndSerialNumber(
            Long tenantId,
            Long companyId,
            Long itemId,
            String serialNumber
    );

    boolean existsByTenantIdAndCompanyIdAndItemIdAndSerialNumber(
            Long tenantId,
            Long companyId,
            Long itemId,
            String serialNumber
    );

    List<InventorySerial> findByTenantIdAndCompanyIdAndItemIdOrderBySerialNumberAsc(
            Long tenantId,
            Long companyId,
            Long itemId
    );

    List<InventorySerial> findByTenantIdAndCompanyIdAndItemIdAndActiveTrueOrderBySerialNumberAsc(
            Long tenantId,
            Long companyId,
            Long itemId
    );
}