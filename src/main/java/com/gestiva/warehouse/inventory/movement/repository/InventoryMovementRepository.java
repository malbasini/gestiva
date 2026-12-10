package com.gestiva.warehouse.inventory.movement.repository;

import com.gestiva.warehouse.inventory.movement.entity.InventoryMovement;
import com.gestiva.warehouse.inventory.valuation.web.CostOfGoodsSoldSummaryRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long>, JpaSpecificationExecutor<InventoryMovement> {

    // Gestiva V2 - Recupero movimento per società
    Optional<InventoryMovement> findByTenantIdAndCompanyIdAndId(
            Long tenantId,
            Long companyId,
            Long id
    );

    // Gestiva V2 - Blocco pessimista del movimento durante lo storno
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    select m
    from InventoryMovement m
    where m.tenantId = :tenantId
      and m.companyId = :companyId
      and m.id = :movementId
    """)
    Optional<InventoryMovement> findByTenantIdAndCompanyIdAndIdForUpdate(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("movementId") Long movementId
    );

    // Gestiva V2 - Movimenti associati a un documento
    List<InventoryMovement> findByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdOrderByIdAsc(
            Long tenantId,
            Long companyId,
            String referenceType,
            Long referenceId
    );

    // Gestiva V2 - Verifica movimenti già registrati per un documento
    boolean existsByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdAndCausalCode(
            Long tenantId,
            Long companyId,
            String referenceType,
            Long referenceId,
            String causalCode
    );

    Optional<InventoryMovement> findByTenantIdAndId(Long tenantId, Long id);

    // Gestiva V2 - Verifica movimenti storici dell'articolo in tutte le società del tenant.
    boolean existsByTenantIdAndItemId(Long tenantId, Long itemId);

    List<InventoryMovement> findByTenantIdAndItemIdOrderByMovementDateAscIdAsc(Long tenantId, Long itemId);

    // Gestiva V2 - Registro movimenti isolato per società
    List<InventoryMovement>
    findByTenantIdAndCompanyIdAndItemIdOrderByMovementDateAscIdAsc(
            Long tenantId,
            Long companyId,
            Long itemId
    );

    // Gestiva V2 - Ultimi dieci movimenti dell'articolo nella società
    List<InventoryMovement>
    findTop10ByTenantIdAndCompanyIdAndItemIdOrderByMovementDateDescIdDesc(
            Long tenantId,
            Long companyId,
            Long itemId
    );


    List<InventoryMovement> findByTenantIdAndReferenceTypeAndReferenceIdOrderByIdAsc(Long tenantId, String referenceType, Long referenceId);

    boolean existsByTenantIdAndReferenceTypeAndReferenceIdAndCausalCode(
            Long tenantId,
            String referenceType,
            Long referenceId,
            String causalCode
    );
    @Query("""
       select distinct m.causalCode
       from InventoryMovement m
       where m.tenantId = :tenantId
         and (upper(m.movementType) = 'OUT' or upper(m.movementType) = 'ADJUSTMENT_OUT')
         and m.causalCode is not null
       order by m.causalCode
       """)
    List<String> findDistinctOutboundCausalCodesByTenantId(@Param("tenantId") Long tenantId);

    @Query("""
        select distinct m.causalCode
        from InventoryMovement m
        where m.tenantId = :tenantId
          and m.companyId = :companyId
          and (
              upper(m.movementType) = 'OUT'
              or upper(m.movementType) = 'ADJUSTMENT_OUT'
          )
          and m.causalCode is not null
        order by m.causalCode
        """)
    List<String> findDistinctOutboundCausalCodesByTenantIdAndCompanyId(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId
    );


    @Query("""
       select new com.gestiva.warehouse.inventory.valuation.web.CostOfGoodsSoldSummaryRow(
           m.itemId,
           coalesce(sum(m.quantity), 0),
           coalesce(sum(m.totalCost), 0)
       )
       from InventoryMovement m
       where m.tenantId = :tenantId
         and (upper(m.movementType) = 'OUT' or upper(m.movementType) = 'ADJUSTMENT_OUT')
         and (
                m.referenceType is null
                or upper(m.referenceType) <> 'LOCATION_TRANSFER'
            )
            and (:itemId is null or m.itemId = :itemId)
         and (:dateFrom is null or m.movementDate >= :dateFrom)
         and (:dateTo is null or m.movementDate <= :dateTo)
       group by m.itemId
       order by m.itemId
       """)



    List<CostOfGoodsSoldSummaryRow> summarizeCostOfGoodsSoldByItem(
            @Param("tenantId") Long tenantId,
            @Param("itemId") Long itemId,
            @Param("dateFrom") java.time.LocalDate dateFrom,
            @Param("dateTo") java.time.LocalDate dateTo
    );

    // Gestiva V2 - Costo del venduto isolato per società
    @Query("""
        select new com.gestiva.warehouse.inventory.valuation.web.CostOfGoodsSoldSummaryRow(
            m.itemId,
            coalesce(sum(m.quantity), 0),
            coalesce(sum(m.totalCost), 0)
        )
        from InventoryMovement m
        where m.tenantId = :tenantId
          and m.companyId = :companyId
          and (
              upper(m.movementType) = 'OUT'
              or upper(m.movementType) = 'ADJUSTMENT_OUT'
          )
          and (
                m.referenceType is null
                or upper(m.referenceType) <> 'LOCATION_TRANSFER'
            )
            and (:itemId is null or m.itemId = :itemId)
          and (:dateFrom is null or m.movementDate >= :dateFrom)
          and (:dateTo is null or m.movementDate <= :dateTo)
        group by m.itemId
        order by m.itemId
        """)
    List<CostOfGoodsSoldSummaryRow> summarizeCostOfGoodsSoldByCompanyAndItem(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("itemId") Long itemId,
            @Param("dateFrom") java.time.LocalDate dateFrom,
            @Param("dateTo") java.time.LocalDate dateTo
    );
    @Query("""
   select coalesce(
       sum(
           case
               when upper(m.movementType) in ('IN', 'ADJUSTMENT_IN') then m.quantity
               when upper(m.movementType) in ('OUT', 'ADJUSTMENT_OUT') then -m.quantity
               else 0
           end
       ), 0
   )
   from InventoryMovement m
      where m.tenantId = :tenantId
      and m.itemId = :itemId
   """)
    BigDecimal calculateInventoryBalance(@Param("tenantId") Long tenantId,
                                         @Param("itemId") Long itemId);


    List<InventoryMovement> findTop10ByTenantIdAndItemIdOrderByMovementDateDescIdDesc(Long tenantId, Long itemId);
    java.util.List<InventoryMovement> findTop10ByTenantIdOrderByMovementDateDescIdDesc(Long tenantId);

    // Gestiva V2 - Ultimi movimenti isolati per società.
    List<InventoryMovement> findTop10ByTenantIdAndCompanyIdOrderByMovementDateDescIdDesc(
            Long tenantId,
            Long companyId
    );



    @Query("""
    select coalesce(
        sum(
            case
                when upper(m.movementType) in ('IN', 'ADJUSTMENT_IN')
                    then m.quantity
                when upper(m.movementType) in ('OUT', 'ADJUSTMENT_OUT')
                    then -m.quantity
                else 0
            end
        ), 0
    )
    from InventoryMovement m
    where m.tenantId = :tenantId
      and m.warehouseId = :warehouseId
      and m.itemId = :itemId
      and (:locationId is null or m.locationId = :locationId)
    """)
    BigDecimal calculateInventoryBalanceByWarehouse(
            @Param("tenantId") Long tenantId,
            @Param("warehouseId") Long warehouseId,
            @Param("itemId") Long itemId,
            @Param("locationId") Long locationId
    );
    // Gestiva V2 - Giacenza esclusivamente senza ubicazione.
    // Destinata alla verifica operativa degli scarichi locationId null.
    @Query("""
        select coalesce(
            sum(
                case
                    when upper(m.movementType) in ('IN', 'ADJUSTMENT_IN')
                        then m.quantity
                    when upper(m.movementType) in ('OUT', 'ADJUSTMENT_OUT')
                        then -m.quantity
                    else 0
                end
            ), 0
        )
        from InventoryMovement m
        where m.tenantId = :tenantId
          and m.companyId = :companyId
          and m.warehouseId = :warehouseId
          and m.itemId = :itemId
          and m.locationId is null
        """)
    BigDecimal calculateUnlocatedInventoryBalanceByCompanyAndWarehouse(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("warehouseId") Long warehouseId,
            @Param("itemId") Long itemId
    );

    // Gestiva V2 - Giacenza per società, magazzino e ubicazione
    @Query("""
        select coalesce(
            sum(
                case
                    when upper(m.movementType) in ('IN', 'ADJUSTMENT_IN')
                        then m.quantity
                    when upper(m.movementType) in ('OUT', 'ADJUSTMENT_OUT')
                        then -m.quantity
                    else 0
                end
            ), 0
        )
        from InventoryMovement m
        where m.tenantId = :tenantId
          and m.companyId = :companyId
          and m.warehouseId = :warehouseId
          and m.itemId = :itemId
          and (:locationId is null or m.locationId = :locationId)
        """)
    BigDecimal calculateInventoryBalanceByCompanyAndWarehouse(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("warehouseId") Long warehouseId,
            @Param("itemId") Long itemId,
            @Param("locationId") Long locationId
    );

    // Gestiva V2 - Verifica movimenti registrati successivamente
    // per lo stesso articolo, società e magazzino.
    boolean existsByTenantIdAndCompanyIdAndWarehouseIdAndItemIdAndIdGreaterThan(
            Long tenantId,
            Long companyId,
            Long warehouseId,
            Long itemId,
            Long movementId
    );

    // Gestiva V2 - Verifica movimenti successivi ancora attivi.
    // Esclude movimenti originali già stornati e movimenti compensativi.
    @Query("""
    select case when count(m) > 0 then true else false end
    from InventoryMovement m
    where m.tenantId = :tenantId
      and m.companyId = :companyId
      and m.warehouseId = :warehouseId
      and m.itemId = :itemId
      and m.id > :movementId
      and m.reversed = false
      and m.reversalOfMovementId is null
    """)
    boolean existsSubsequentActiveOriginalMovements(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("warehouseId") Long warehouseId,
            @Param("itemId") Long itemId,
            @Param("movementId") Long movementId
    );

    /**
     * Identificativi degli articoli movimentati
     * nella società selezionata.
     *
     * Include gli articoli con giacenza finale zero.
     * Esclude i movimenti delle altre società.
     */
    @Query("""
            select distinct m.itemId
            from InventoryMovement m
            where m.tenantId = :tenantId
              and m.companyId = :companyId
            """)
    List<Long> findDistinctItemIdsByTenantIdAndCompanyId(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId
    );


    /**
     * Restituisce gli articoli con giacenza diversa da zero
     * nella specifica ubicazione.
     *
     * Usa le medesime causali del calcolo giacenze esistente.
     * Include saldi positivi e negativi.
     */
    @Query("""
            select m.itemId
            from InventoryMovement m
            where m.tenantId = :tenantId
              and m.companyId = :companyId
              and m.warehouseId = :warehouseId
              and m.locationId = :locationId
            group by m.itemId
            having coalesce(sum(
                case
                    when upper(m.movementType) in ('IN', 'ADJUSTMENT_IN')
                        then m.quantity
                    when upper(m.movementType) in ('OUT', 'ADJUSTMENT_OUT')
                        then -m.quantity
                    else 0
                end
            ), 0) <> 0
            """)
    List<Long> findItemIdsWithNonZeroBalanceByLocation(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId
    );



    @Query("""
            select m.itemId
            from InventoryMovement m
            where m.tenantId = :tenantId
              and m.companyId = :companyId
              and m.warehouseId = :warehouseId
            group by m.itemId, m.locationId, m.lotId
            having sum(
                case
                    when upper(m.movementType) in ('IN', 'ADJUSTMENT_IN') then m.quantity
                    when upper(m.movementType) in ('OUT', 'ADJUSTMENT_OUT') then -m.quantity
                    else 0
                end
            ) <> 0
            """)
    List<Long> findItemIdsWithNonZeroBalanceByWarehouse(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("warehouseId") Long warehouseId
    );

    // =====================================================
    // GESTIVA V2 - MOVIMENTAZIONE PER LOTTO V14
    // =====================================================

    /**
     * Giacenza fisica per contesto esatto.
     *
     * NULL locationId identifica esclusivamente i movimenti
     * senza ubicazione.
     *
     * NULL lotId identifica esclusivamente i movimenti
     * senza lotto.
     *
     * Include movimenti originali e compensativi secondo
     * la semantica delle giacenze gia esistente.
     */
    @Query("""
            select coalesce(sum(
                case
                    when upper(m.movementType)
                         in ('IN', 'ADJUSTMENT_IN')
                        then m.quantity
                    when upper(m.movementType)
                         in ('OUT', 'ADJUSTMENT_OUT')
                        then -m.quantity
                    else 0
                end
            ), 0)
            from InventoryMovement m
            where m.tenantId = :tenantId
              and m.companyId = :companyId
              and m.warehouseId = :warehouseId
              and m.itemId = :itemId
              and (
                  m.locationId = :locationId
                  or (
                      :locationId is null
                      and m.locationId is null
                  )
              )
              and (
                  m.lotId = :lotId
                  or (
                      :lotId is null
                      and m.lotId is null
                  )
              )
            """)
    BigDecimal calculateInventoryBalanceByExactLotContext(
            @Param("tenantId") Long tenantId,
            @Param("companyId") Long companyId,
            @Param("warehouseId") Long warehouseId,
            @Param("locationId") Long locationId,
            @Param("itemId") Long itemId,
            @Param("lotId") Long lotId
    );

    /**
     * Storico societario dei movimenti del lotto.
     *
     * Include anche i movimenti originali stornati
     * e i relativi movimenti compensativi.
     *
     * NULL lotId identifica lo storico senza lotto.
     */
    List<InventoryMovement>
    findByTenantIdAndCompanyIdAndItemIdAndLotIdOrderByMovementDateAscIdAsc(
            Long tenantId,
            Long companyId,
            Long itemId,
            Long lotId
    );

    /**
     * Protezione anagrafica del lotto condiviso.
     *
     * Verifica lo storico in tutte le societa del tenant.
     * Non esclude movimenti stornati.
     */
    boolean existsByTenantIdAndItemIdAndLotId(
            Long tenantId,
            Long itemId,
            Long lotId
    );

    /**
     * Proiezione del saldo di un lotto in uno specifico
     * contesto societario e fisico.
     *
     * Warehouse e location possono essere NULL nei dati
     * storici: tali gruppi non devono essere nascosti.
     */
    interface LotPhysicalBalance {

        Long getCompanyId();

        Long getWarehouseId();

        Long getLocationId();

        BigDecimal getBalance();
    }

    /**
     * Saldi non nulli in tutti i contesti fisici del tenant.
     *
     * Necessario per impedire compensazioni tra giacenze
     * positive e negative appartenenti a contesti diversi.
     *
     * lotId obbligatorio: NULL non seleziona alcun gruppo.
     *
     * Contratto destinato alle verifiche anagrafiche
     * tenant-wide, non alle consultazioni societarie.
     */
    @Query("""
            select
                m.companyId as companyId,
                m.warehouseId as warehouseId,
                m.locationId as locationId,
                coalesce(sum(
                    case
                        when upper(m.movementType)
                             in ('IN', 'ADJUSTMENT_IN')
                            then m.quantity
                        when upper(m.movementType)
                             in ('OUT', 'ADJUSTMENT_OUT')
                            then -m.quantity
                        else 0
                    end
                ), 0) as balance
            from InventoryMovement m
            where m.tenantId = :tenantId
              and m.itemId = :itemId
              and m.lotId = :lotId
            group by
                m.companyId,
                m.warehouseId,
                m.locationId
            having coalesce(sum(
                case
                    when upper(m.movementType)
                         in ('IN', 'ADJUSTMENT_IN')
                        then m.quantity
                    when upper(m.movementType)
                         in ('OUT', 'ADJUSTMENT_OUT')
                        then -m.quantity
                    else 0
                end
            ), 0) <> 0
            order by
                m.companyId asc,
                m.warehouseId asc,
                m.locationId asc
            """)
    List<LotPhysicalBalance> findNonZeroLotBalancesByPhysicalContext(
            @Param("tenantId") Long tenantId,
            @Param("itemId") Long itemId,
            @Param("lotId") Long lotId
    );
}