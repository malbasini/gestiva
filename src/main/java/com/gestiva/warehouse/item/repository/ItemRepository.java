package com.gestiva.warehouse.item.repository;

import com.gestiva.warehouse.item.entity.ItemType;
import com.gestiva.warehouse.item.entity.Item;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long>, JpaSpecificationExecutor<Item> {

    Optional<Item> findByTenantIdAndId(Long tenantId, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Item i where i.tenantId = :tenantId and i.id = :id")
    Optional<Item> findByTenantIdAndIdForUpdate(@Param("tenantId") Long tenantId, @Param("id") Long id);

    @EntityGraph(attributePaths = {"baseUom"})
    Optional<Item> findWithBaseUomByTenantIdAndId(Long tenantId, Long id);
    Optional<Item> findByTenantIdAndCode(Long tenantId, String code);
    boolean existsByTenantIdAndCode(Long tenantId, String code);
    boolean existsByTenantIdAndBaseUom_IdAndActiveTrue(Long tenantId, Long uomId);
    List<Item> findByTenantIdAndActiveTrueOrderByNameAsc(Long tenantId);
    List<Item> findByTenantIdAndActiveTrueOrderByCodeAsc(Long tenantId);
    List<Item> findByTenantIdOrderByCodeAsc(Long tenantId);
    long countByTenantIdAndItemType(Long tenantId, ItemType itemType);
}
