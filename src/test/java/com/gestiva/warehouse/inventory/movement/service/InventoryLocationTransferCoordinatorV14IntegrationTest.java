package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.movement.repository.*;
import com.gestiva.warehouse.inventory.valuation.repository.*;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;

import org.junit.jupiter.api.Test;

import java.lang.reflect.ParameterizedType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryLocationTransferCoordinatorV14IntegrationTest {

    static final Long T=2L,C=1L,W=5L,I=10L;
    static final Long S=100L,D=200L,L=300L;

    static final LocalDate DATE=LocalDate.of(2026,12,3);
    static final BigDecimal Q=new BigDecimal("7.000");

    static final String NOTES="Collaudo Coordinator V14";
    static final String KEY="OBS08-COR-V14-001";

    static class F {

        final WarehouseRepository warehouses =
            mock(WarehouseRepository.class);

        final InventoryLocationTransferRepository transfers =
            mock(InventoryLocationTransferRepository.class);

        final InventoryLocationTransferAllocationRepository allocations =
            mock(InventoryLocationTransferAllocationRepository.class);

        final InventoryLayerRepository layers =
            mock(InventoryLayerRepository.class);

        final InventoryLayerConsumptionRepository consumptions =
            mock(InventoryLayerConsumptionRepository.class);

        final InventoryMovementService movements =
            mock(InventoryMovementService.class);

        final InventoryValuationService valuation =
            mock(InventoryValuationService.class);

        final InventoryLocationTransferPostedEvidenceService evidence =
            mock(InventoryLocationTransferPostedEvidenceService.class);

        final InventoryLocationTransferAtomicPostingWriter writer =
            mock(InventoryLocationTransferAtomicPostingWriter.class);

        final InventoryLocationTransferTrackingValidator validator =
            mock(InventoryLocationTransferTrackingValidator.class);

        final InventoryLocationTransferAtomicPostingCoordinator coordinator =
            new InventoryLocationTransferAtomicPostingCoordinator(
                warehouses,
                transfers,
                allocations,
                layers,
                consumptions,
                movements,
                valuation,
                evidence,
                writer,
                validator
            );

        void warehouseExists() {

            try {

                var method=WarehouseRepository.class.getMethod(
                    "findByTenantAndCompanyAndIdForUpdate",
                    Long.class,Long.class,Long.class);

                var type=(ParameterizedType)
                    method.getGenericReturnType();

                Object warehouse=mock(
                    (Class<?>)type.getActualTypeArguments()[0]);

                doReturn(Optional.of(warehouse))
                    .when(warehouses)
                    .findByTenantAndCompanyAndIdForUpdate(T,C,W);

            } catch(ReflectiveOperationException e) {
                throw new AssertionError(
                    "WAREHOUSE_FIXTURE_ERROR",e);
            }
        }

        void prepareNew(Long source) {

            warehouseExists();

            when(transfers
                .findByTenantIdAndCompanyIdAndOperationKey(T,C,KEY))
                .thenReturn(Optional.empty());

            // Stub del solo contratto V14.
            when(writer.write(
                T,C,W,I,null,source,D,Q,DATE,NOTES,KEY))
                .thenReturn(700L);
        }

        InventoryLocationTransfer existing(Long lot) {

            warehouseExists();

            var h=new InventoryLocationTransfer();

            h.setId(700L);
            h.setTenantId(T);
            h.setCompanyId(C);
            h.setWarehouseId(W);
            h.setItemId(I);
            h.setLotId(lot);

            h.setSourceLocationId(S);
            h.setTargetLocationId(D);

            h.setQuantity(Q);
            h.setMovementDate(DATE);
            h.setOperationKey(KEY);

            h.setStatus("POSTED");
            h.setOutMovementId(701L);
            h.setInMovementId(702L);

            when(transfers
                .findByTenantIdAndCompanyIdAndOperationKey(T,C,KEY))
                .thenReturn(Optional.of(h));

            return h;
        }

        Long postLegacy(Long source) {
            return coordinator.post(
                T,C,W,I,source,D,Q,DATE,NOTES,KEY);
        }

        Long postV14(Long lot,Long source) {
            return coordinator.post(
                T,C,W,I,lot,source,D,Q,DATE,NOTES,KEY);
        }

        void verifyV14(Long source) {
            verify(writer,times(1)).write(
                T,C,W,I,null,source,D,Q,DATE,NOTES,KEY);

            verifyNoMoreInteractions(writer);
        }

        void noDirectPersistence() {

            verifyNoInteractions(
                allocations,layers,consumptions,
                movements,valuation);

            verify(transfers,never()).save(any());
            verify(transfers,never()).saveAndFlush(any());
        }
    }

    @Test
    void COR_01_legacyNoneUsesV14Writer() {

        var f=new F();

        f.prepareNew(S);

        assertEquals(
            700L,f.postLegacy(S),
            "RED_COR_LEGACY_DELEGATION");

        f.verifyV14(S);
        f.noDirectPersistence();
    }

    @Test
    void COR_02_explicitNoneUsesV14Writer() {

        var f=new F();

        f.prepareNew(S);

        assertEquals(
            700L,f.postV14(null,S),
            "RED_COR_EXPLICIT_DELEGATION");

        f.verifyV14(S);
        f.noDirectPersistence();
    }

    @Test
    void COR_03_allParametersIncludingNullSourcePreserved() {

        var f=new F();

        f.prepareNew(null);

        assertEquals(
            700L,f.postV14(null,null),
            "RED_COR_UNLOCATED_DELEGATION");

        f.verifyV14(null);

        verify(f.validator)
            .validateNewPosting(T, C,I,null);

        f.noDirectPersistence();
    }

    @Test
    void COR_04_oldWriterOverloadNeverInvoked() {

        var f=new F();

        f.prepareNew(S);

        // Entrambi gli overload restituiscono lo stesso ID.
        // Il controllo deve rilevare il percorso errato,
        // indipendentemente dal risultato del posting.
        when(f.writer.write(
            T,C,W,I,S,D,Q,DATE,NOTES,KEY))
            .thenReturn(700L);

        assertEquals(700L,f.postLegacy(S));

        assertDoesNotThrow(
            ()->verify(f.writer,never()).write(
                T,C,W,I,S,D,Q,DATE,NOTES,KEY),
            "RED_COR_LEGACY_WRITER_BYPASS");

        f.verifyV14(S);
        f.noDirectPersistence();
    }

    @Test
    void COR_05_lockLookupValidationAndWriterOrder() {

        var f=new F();

        f.prepareNew(S);

        f.postV14(null,S);

        var order=inOrder(
            f.warehouses,
            f.transfers,
            f.validator,
            f.writer
        );

        order.verify(f.warehouses)
            .findByTenantAndCompanyAndIdForUpdate(T,C,W);

        order.verify(f.transfers)
            .findByTenantIdAndCompanyIdAndOperationKey(T,C,KEY);

        order.verify(f.validator)
            .validateNewPosting(T, C,I,null);

        assertDoesNotThrow(
            ()->order.verify(f.writer).write(
                T,C,W,I,null,S,D,Q,DATE,NOTES,KEY),
            "RED_COR_V14_LOCK_ORDER");

        order.verifyNoMoreInteractions();

        verifyNoInteractions(f.evidence);

        f.noDirectPersistence();
    }

    @Test
    void COR_06_writerExceptionPropagatesWithoutFallback() {

        var f=new F();

        f.prepareNew(S);

        var expected=new BusinessException(
            "Errore simulato Writer V14");

        when(f.writer.write(
            T,C,W,I,null,S,D,Q,DATE,NOTES,KEY))
            .thenThrow(expected);

        var actual=assertThrows(
            BusinessException.class,
            ()->f.postV14(null,S),
            "RED_COR_WRITER_EXCEPTION_NOT_PROPAGATED");

        assertSame(expected,actual);

        f.verifyV14(S);

        verifyNoInteractions(f.evidence);

        f.noDirectPersistence();
    }

    @Test
    void COR_07_noneReplayUsesHistoricalEvidenceOnly() {

        var f=new F();

        var existing=f.existing(null);

        assertEquals(700L,f.postV14(null,S));

        verify(f.evidence)
            .verifyPostedCompleteness(existing);

        verifyNoInteractions(f.validator,f.writer);

        f.noDirectPersistence();
    }

    @Test
    void COR_08_inconsistentEvidencePreventsReplay() {

        var f=new F();

        var existing=f.existing(null);

        var expected=new BusinessException(
            "Evidenze sorgente incoerenti");

        doThrow(expected)
            .when(f.evidence)
            .verifyPostedCompleteness(existing);

        var actual=assertThrows(
            BusinessException.class,
            ()->f.postV14(null,S));

        assertSame(expected,actual);

        verify(f.evidence)
            .verifyPostedCompleteness(existing);

        verifyNoInteractions(f.validator,f.writer);

        f.noDirectPersistence();
    }

    @Test
    void COR_09_newLotGateRemainsActive() {

        var f=new F();

        f.prepareNew(S);

        when(f.writer.write(
            T,C,W,I,L,S,D,Q,DATE,NOTES,KEY))
            .thenReturn(700L);

        assertEquals(700L,f.postV14(L,S));

        var order=inOrder(
            f.warehouses,
            f.transfers,
            f.validator,
            f.writer);

        order.verify(f.warehouses)
            .findByTenantAndCompanyAndIdForUpdate(T,C,W);

        order.verify(f.transfers)
            .findByTenantIdAndCompanyIdAndOperationKey(
                T,C,KEY);

        order.verify(f.validator)
            .validateNewPosting(T, C,I,L);

        order.verify(f.writer)
            .write(T,C,W,I,L,S,D,Q,DATE,NOTES,KEY);

        verifyNoMoreInteractions(f.writer);
        verifyNoInteractions(f.evidence);

        f.noDirectPersistence();
    }

    @Test
    void COR_10_lotReplayGateRemainsActive() {

        var f=new F();

        var existing=f.existing(L);

        assertEquals(700L,f.postV14(L,S));

        verify(f.evidence)
            .verifyPostedCompleteness(existing);

        verifyNoInteractions(f.validator,f.writer);

        f.noDirectPersistence();
    }
}
