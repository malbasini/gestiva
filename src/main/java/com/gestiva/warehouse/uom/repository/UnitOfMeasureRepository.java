package com.gestiva.warehouse.uom.repository;

import com.gestiva.warehouse.uom.entity.UnitOfMeasure;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UnitOfMeasureRepository
        extends JpaRepository<UnitOfMeasure, Long> {

    Optional<UnitOfMeasure> findByTenantIdAndId(
            Long tenantId,
            Long id
    );

    Optional<UnitOfMeasure> findByTenantIdAndCode(
            Long tenantId,
            String code
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UnitOfMeasure u where u.tenantId = :tenantId and u.id = :uomId")
    Optional<UnitOfMeasure> findByTenantAndIdForUpdate(
            @Param("tenantId") Long tenantId, @Param("uomId") Long uomId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UnitOfMeasure u where u.tenantId = :tenantId and u.code = :code")
    Optional<UnitOfMeasure> findByTenantAndCodeForUpdate(
            @Param("tenantId") Long tenantId, @Param("code") String code);

    List<UnitOfMeasure> findByTenantIdAndActiveTrueOrderByCodeAsc(
            Long tenantId
    );

    boolean existsByTenantIdAndCode(
            Long tenantId,
            String code
    );

    List<UnitOfMeasure> findByTenantId(Long tenantId);
}