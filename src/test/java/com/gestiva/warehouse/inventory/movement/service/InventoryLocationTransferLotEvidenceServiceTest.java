package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.entity.*;
import com.gestiva.warehouse.inventory.movement.repository.*;
import com.gestiva.warehouse.inventory.valuation.entity.*;
import com.gestiva.warehouse.inventory.valuation.repository.*;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.gestiva.warehouse.inventory.movement.service
    .InventoryLocationTransferLotEvidenceContractTest.*;

class InventoryLocationTransferLotEvidenceServiceTest {

    static class Fixture {

        final F evidence;

        final InventoryMovementRepository movements =
            mock(InventoryMovementRepository.class);

        final InventoryLocationTransferAllocationRepository allocations =
            mock(InventoryLocationTransferAllocationRepository.class);

        final InventoryLayerConsumptionRepository consumptions =
            mock(InventoryLayerConsumptionRepository.class);

        final InventoryLayerRepository layers =
            mock(InventoryLayerRepository.class);

        final InventoryLocationTransferPostedEvidenceService service =
            new InventoryLocationTransferPostedEvidenceService(
                movements,allocations,consumptions,layers);

        Fixture(Long lot) {

            evidence=new F(lot);

            when(movements.findByTenantIdAndCompanyIdAndId(T,C,OUT))
                .thenReturn(Optional.of(evidence.out));

            when(movements.findByTenantIdAndCompanyIdAndId(T,C,IN))
                .thenReturn(Optional.of(evidence.in));

            when(allocations
                .findByTenantIdAndCompanyIdAndTransferIdOrderByIdAsc(T,C,TR))
                .thenReturn(List.of(evidence.allocation));

            when(consumptions
                .findByTenantIdAndCompanyIdAndWarehouseIdAndOutMovementIdOrderByIdAsc(
                    T,C,W,OUT))
                .thenReturn(List.of(evidence.consumption));

            when(layers
                .findByTenantIdAndCompanyIdAndSourceMovementIdOrderByIdAsc(T,C,IN))
                .thenReturn(evidence.targets);

            when(layers.findByTenantIdAndCompanyIdAndId(T,C,SRC))
                .thenReturn(Optional.of(evidence.source));
        }

        void execute() {
            service.verifyPostedCompleteness(evidence.header);
        }

        void verifySourceQuery() {
            verify(layers,times(1))
                .findByTenantIdAndCompanyIdAndId(T,C,SRC);
        }

        void verifyAllReads() {
            verify(movements).findByTenantIdAndCompanyIdAndId(T,C,OUT);
            verify(movements).findByTenantIdAndCompanyIdAndId(T,C,IN);

            verify(allocations)
                .findByTenantIdAndCompanyIdAndTransferIdOrderByIdAsc(T,C,TR);

            verify(consumptions)
                .findByTenantIdAndCompanyIdAndWarehouseIdAndOutMovementIdOrderByIdAsc(
                    T,C,W,OUT);

            verify(layers)
                .findByTenantIdAndCompanyIdAndSourceMovementIdOrderByIdAsc(T,C,IN);

            verifySourceQuery();

            verifyNoMoreInteractions(
                movements,allocations,consumptions,layers);
        }

        void rejectsAfterSourceRead() {
            assertThrows(BusinessException.class,this::execute);
            verifySourceQuery();
        }
    }

    @Test
    void PES_01_coherentLotEvidence() {
        var f=new Fixture(L);
        assertDoesNotThrow(f::execute,
            "RED_PES_LOT_EVIDENCE_NOT_CONNECTED");
        f.verifySourceQuery();
    }

    @Test
    void PES_02_coherentNoneEvidence() {
        var f=new Fixture(null);
        assertDoesNotThrow(f::execute);
        f.verifySourceQuery();
    }

    @Test
    void PES_03_sourceQueryIsScoped() {
        var f=new Fixture(null);
        assertDoesNotThrow(f::execute);
        f.verifyAllReads();
    }

    @Test
    void PES_04_closedSourceIsAccepted() {
        var f=new Fixture(L);
        f.evidence.source.setRemainingQty(b("0.000"));
        f.evidence.source.setClosed(true);
        assertDoesNotThrow(f::execute,
            "RED_PES_HISTORICAL_SOURCE_NOT_CONNECTED");
        f.verifySourceQuery();
    }

    @Test
    void PES_05_missingSourceIsRejected() {
        var f=new Fixture(null);

        when(f.layers.findByTenantIdAndCompanyIdAndId(T,C,SRC))
            .thenReturn(Optional.empty());

        assertThrows(BusinessException.class,f::execute,
            "RED_PES_MISSING_SOURCE_BYPASS");

        f.verifySourceQuery();
    }

    @Test
    void PES_06_duplicateSourceAllocationIsRejected() {
        var f=new Fixture(null);

        when(f.allocations
            .findByTenantIdAndCompanyIdAndTransferIdOrderByIdAsc(T,C,TR))
            .thenReturn(List.of(
                f.evidence.allocation,f.evidence.allocation));

        assertThrows(BusinessException.class,f::execute);

        // Contratto V14: identificativi duplicati rifiutati
        // esplicitamente prima di ogni lettura sorgente.
        BusinessException failure=
            assertThrows(BusinessException.class,f::execute);

        assertTrue(failure.getMessage().contains(
            "Layer sorgente duplicato nelle allocazioni"),
            "RED_PES_DUPLICATE_SOURCE_GUARD");

        verify(f.layers,never())
            .findByTenantIdAndCompanyIdAndId(T,C,SRC);
    }

    @Test
    void PES_07_foreignCompanySourceIsRejected() {
        var f=new Fixture(null);
        f.evidence.source.setCompanyId(2L);
        assertThrows(BusinessException.class,f::execute,
            "RED_PES_FOREIGN_COMPANY_BYPASS");
        f.verifySourceQuery();
    }

    @Test
    void PES_08_foreignTenantSourceIsRejected() {
        var f=new Fixture(null);
        f.evidence.source.setTenantId(99L);
        assertThrows(BusinessException.class,f::execute,
            "RED_PES_FOREIGN_TENANT_BYPASS");
        f.verifySourceQuery();
    }

    @Test
    void PES_09_wrongSourceLotIsRejected() {
        var f=new Fixture(null);
        f.evidence.source.setLotId(L);
        assertThrows(BusinessException.class,f::execute,
            "RED_PES_SOURCE_LOT_BYPASS");
        f.verifySourceQuery();
    }

    @Test
    void PES_10_wrongSourceCostIsRejected() {
        var f=new Fixture(null);
        f.evidence.source.setUnitCost(b("5.8000"));
        assertThrows(BusinessException.class,f::execute,
            "RED_PES_SOURCE_COST_BYPASS");
        f.verifySourceQuery();
    }

    @Test
    void PES_11_completeEvidenceNeverWrites() {
        var f=new Fixture(L);
        assertDoesNotThrow(f::execute,
            "RED_PES_COMPLETE_EVIDENCE_NOT_CONNECTED");
        f.verifyAllReads();
    }

    @Test
    void PES_12_transactionRemainsReadOnly() throws Exception {

        var method=InventoryLocationTransferPostedEvidenceService.class
            .getMethod("verifyPostedCompleteness",
                InventoryLocationTransfer.class);

        Transactional transaction=
            method.getAnnotation(Transactional.class);

        assertNotNull(transaction);
        assertTrue(transaction.readOnly());
    }
}
