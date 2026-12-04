package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.entity.InventoryLocationTransfer;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferLotWriterTest.*;

class InventoryLocationTransferWriterEvidenceTest {

    @org.junit.jupiter.api.BeforeEach
    void beginAtomicTestTransaction() {
        InventoryLocationTransferAtomicPostingTestSupport.begin();
    }

    @org.junit.jupiter.api.AfterEach
    void rollbackAtomicTestTransaction() {
        InventoryLocationTransferAtomicPostingTestSupport.rollback();
    }


    /**
     * Riutilizza la fixture Writer LOT gia certificata.
     * Adatta esclusivamente il contesto NONE nei mock
     * della presente suite.
     */
    static class EvidenceFixture extends F {

        void prepareNone(List<InventoryLayer> sources) {

            super.prepare(S, sources);

            when(lr.findOpenLayersByExactLotContextForUpdate(
                    T,C,W,S,I,null))
                    .thenReturn(sources);

            super.persistence(S);

            doAnswer(InventoryLocationTransferAtomicPostingTestSupport.movementAnswer(701L)).when(ms).registerLocationTransferMovement(
                    T,C,W,S,I,null,DATE,"OUT",Q,
                    null,700L,NOTES);

            doAnswer(InventoryLocationTransferAtomicPostingTestSupport.movementAnswer(702L)).when(ms).registerLocationTransferMovement(
                    eq(T),eq(C),eq(W),eq(D),eq(I),
                    isNull(),eq(DATE),eq("IN"),eq(Q),
                    any(BigDecimal.class),
                    eq(700L),eq(NOTES));

            out.setLotId(null);
            in.setLotId(null);
        }

        InventoryLayer source(
                Long id,
                String quantity,
                String cost,
                int dateOffset) {

            return layer(
                    id,null,S,quantity,cost,
                    OLD.plusDays(dateOffset));
        }

        void postNone() {

            assertEquals(700L,write(null,S));

            assertEquals(
                    List.of("PENDING","POSTED"),
                    statuses);

            assertEquals("POSTED",header.getStatus());
            assertNull(header.getLotId());

            verify(tr,times(2))
                    .saveAndFlush(
                            any(InventoryLocationTransfer.class));
        }

        /**
         * Introduce una incoerenza dopo il piano FIFO
         * e dopo la costruzione del layer destinazione.
         *
         * Non modifica il piano FIFO ne i relativi costi.
         * Simula una sorgente non piu riconciliabile.
         */
        void mutateSourceDuringPosting(
                InventoryLayer source,
                Consumer<InventoryLayer> mutation) {

            when(ar.save(any())).thenAnswer(invocation -> {

                var allocation =
                    (com.gestiva.warehouse.inventory.movement.entity
                        .InventoryLocationTransferAllocation)
                        invocation.getArgument(0);

                allocation.setId(1100L+linked.size());
                linked.add(allocation);

                mutation.accept(source);

                return allocation;
            });
        }

        void rejectInconsistentSource(
                InventoryLayer source,
                Consumer<InventoryLayer> mutation,
                String marker) {

            prepareNone(List.of(source));

            mutateSourceDuringPosting(source,mutation);

            assertThrows(
                    BusinessException.class,
                    ()->write(null,S),
                    marker);

            // Il caso negativo deve aver raggiunto
            // la fase delle evidenze FIFO.
            assertEquals(1,linked.size());
            assertEquals(1,consumed.size());
            assertEquals(1,targets.size());

            // Nessun salvataggio finale POSTED.
            assertEquals(
                    List.of("PENDING"),
                    statuses);

            verify(tr,times(1))
                    .saveAndFlush(
                            any(InventoryLocationTransfer.class));
        }
    }

    @Test
    void WEV_01_coherentNoneEvidencePasses() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"10.000","5.2000",0);

        f.prepareNone(List.of(a));
        f.postNone();

        assertEquals(1,f.linked.size());
        assertEquals(801L,f.linked.get(0).getSourceLayerId());

        assertEquals(
                b("36.4000"),f.out.getTotalCost());

        assertEquals(
                b("36.4000"),f.in.getTotalCost());

        assertEquals(
                b("3.000"),a.getRemainingQty());

        assertNull(f.targets.get(0).getLotId());
    }

    @Test
    void WEV_02_multipleConsumedLayersPass() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"4.000","5.2000",0);

        var z=f.source(
                802L,"8.000","5.8000",1);

        f.prepareNone(List.of(a,z));
        f.postNone();

        assertEquals(2,f.linked.size());
        assertEquals(2,f.consumed.size());
        assertEquals(2,f.targets.size());

        assertEquals(
                b("38.2000"),f.out.getTotalCost());

        assertEquals(
                b("38.2000"),f.in.getTotalCost());

        assertEquals(
                b("4.000"),f.linked.get(0).getAllocatedQty());

        assertEquals(
                b("3.000"),f.linked.get(1).getAllocatedQty());
    }

    @Test
    void WEV_03_unusedLayersExcludedFromEvidence() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"4.000","5.2000",0);

        var z=f.source(
                802L,"8.000","5.8000",1);

        var unused=f.source(
                803L,"5.000","9.0000",2);

        f.prepareNone(List.of(a,z,unused));
        f.postNone();

        assertEquals(2,f.linked.size());
        assertEquals(2,f.consumed.size());
        assertEquals(2,f.targets.size());

        assertTrue(f.linked.stream().noneMatch(
                x->Long.valueOf(803L)
                        .equals(x.getSourceLayerId())));

        assertEquals(
                b("5.000"),unused.getRemainingQty());

        assertFalse(unused.isClosed());

        verify(f.lr,never()).save(same(unused));
    }

    @Test
    void WEV_04_fullyConsumedSourcePasses() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"7.000","5.2000",0);

        f.prepareNone(List.of(a));
        f.postNone();

        assertEquals(
                b("0.000"),a.getRemainingQty());

        assertTrue(a.isClosed());

        assertEquals(
                b("7.000"),a.getOriginalQty());
    }

    @Test
    void WEV_05_partialSourcePasses() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"9.000","5.2000",0);

        f.prepareNone(List.of(a));
        f.postNone();

        assertEquals(
                b("2.000"),a.getRemainingQty());

        assertFalse(a.isClosed());

        assertEquals(
                b("9.000"),a.getOriginalQty());
    }

    @Test
    void WEV_06_sourceLotMutationRejected() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"10.000","5.2000",0);

        f.rejectInconsistentSource(
                a,
                x->x.setLotId(L),
                "RED_WRITER_SOURCE_LOT_BYPASS");
    }

    @Test
    void WEV_07_sourceCostMutationRejected() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"10.000","5.2000",0);

        f.rejectInconsistentSource(
                a,
                x->x.setUnitCost(b("9.0000")),
                "RED_WRITER_SOURCE_COST_BYPASS");
    }

    @Test
    void WEV_08_sourceDateMutationRejected() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"10.000","5.2000",0);

        f.rejectInconsistentSource(
                a,
                x->x.setLayerDate(OLD.minusDays(1)),
                "RED_WRITER_SOURCE_DATE_BYPASS");
    }

    @Test
    void WEV_09_sourceContextMutationPreventsFinalPosting() {

        var f=new EvidenceFixture();

        var a=f.source(
                801L,"10.000","5.2000",0);

        f.rejectInconsistentSource(
                a,
                x->x.setCompanyId(99L),
                "RED_WRITER_SOURCE_CONTEXT_BYPASS");
    }

    @Test
    void WEV_10_lotCompletionGateRemainsActive() {

        var f=new F();

        var a=f.layer(
                801L,L,S,"10.000","5.2000",OLD);

        f.prepare(S,List.of(a));
        f.persistence(S);

        f.posted(f.write(L,S));

        assertEquals(1,f.linked.size());
        assertEquals(1,f.consumed.size());
        assertEquals(1,f.targets.size());

        verify(f.tr,times(2))
                .saveAndFlush(
                        any(InventoryLocationTransfer.class));
    }
}
