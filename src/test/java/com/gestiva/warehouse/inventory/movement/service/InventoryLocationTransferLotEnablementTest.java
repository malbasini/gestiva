package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.valuation.entity.InventoryLayer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferLotWriterTest.*;

import static com.gestiva.warehouse.inventory.movement.service
        .InventoryLocationTransferAtomicPostingTestSupport.*;

/**
 * OBS-08 - abilitazione controllata LOT.
 *
 * Test first contro i tre blocchi temporanei.
 * Nessun repository reale.
 * Nessuna connessione al database.
 *
 * Le fixture riutilizzate sono quelle certificate
 * nella baseline 11F.6C - 278 GREEN.
 */
class InventoryLocationTransferLotEnablementTest {

    private static final String NEW_GATE =
        "Posting LOT temporaneamente non abilitato.";

    private static final String REPLAY_GATE =
        "Riutilizzo LOT temporaneamente non abilitato.";

    private static final String WRITER_GATE =
        "Completamento LOT temporaneamente non abilitato.";

    @BeforeEach
    void beginTransaction() {

        begin();
    }

    @AfterEach
    void rollbackTransaction() {

        rollback();
    }

    private static InventoryLocationTransferCoordinatorV14IntegrationTest.F
            newCoordinator(Long source) {

        var f=new
            InventoryLocationTransferCoordinatorV14IntegrationTest.F();

        f.prepareNew(source);

        when(f.writer.write(
            InventoryLocationTransferCoordinatorV14IntegrationTest.T,
            InventoryLocationTransferCoordinatorV14IntegrationTest.C,
            InventoryLocationTransferCoordinatorV14IntegrationTest.W,
            InventoryLocationTransferCoordinatorV14IntegrationTest.I,
            InventoryLocationTransferCoordinatorV14IntegrationTest.L,
            source,
            InventoryLocationTransferCoordinatorV14IntegrationTest.D,
            InventoryLocationTransferCoordinatorV14IntegrationTest.Q,
            InventoryLocationTransferCoordinatorV14IntegrationTest.DATE,
            InventoryLocationTransferCoordinatorV14IntegrationTest.NOTES,
            InventoryLocationTransferCoordinatorV14IntegrationTest.KEY
        )).thenReturn(700L);

        return f;
    }

    private static void verifyCoordinatorNoWrites(
            InventoryLocationTransferCoordinatorV14IntegrationTest.F f) {

        verifyNoInteractions(
            f.allocations,
            f.layers,
            f.consumptions,
            f.movements,
            f.valuation
        );

        verify(f.transfers,never()).saveAndFlush(any());
    }

    private static void verifyNewPosting(
            InventoryLocationTransferCoordinatorV14IntegrationTest.F f,
            Long source) {

        var order=inOrder(
            f.warehouses,
            f.transfers,
            f.validator,
            f.writer
        );

        order.verify(f.warehouses)
            .findByTenantAndCompanyAndIdForUpdate(T,C,W);

        order.verify(f.transfers)
            .findByTenantIdAndCompanyIdAndOperationKey(
                T,C,
                InventoryLocationTransferCoordinatorV14IntegrationTest.KEY
            );

        order.verify(f.validator)
            .validateNewPosting(T, C,I,L);

        order.verify(f.writer)
            .write(
                T,C,W,I,L,source,D,Q,DATE,
                InventoryLocationTransferCoordinatorV14IntegrationTest.NOTES,
                InventoryLocationTransferCoordinatorV14IntegrationTest.KEY
            );

        verifyNoInteractions(f.evidence);

        verifyCoordinatorNoWrites(f);
    }

    /**
     * Prepara una fixture Writer LOT con uno o piu
     * layer appartenenti allo stesso contesto.
     */
    private static F writer(
            Long source,
            List<InventoryLayer> layers) {

        var f=new F();

        f.prepare(source,layers);
        f.persistence(source);

        return f;
    }

    private static void assertPosted(
            F f,
            Long source,
            int allocations,
            String totalCost) {

        assertEquals(700L,f.header.getId());

        assertEquals(
            List.of("PENDING","POSTED"),
            f.statuses);

        assertEquals("POSTED",f.header.getStatus());
        assertEquals(T,f.header.getTenantId());
        assertEquals(C,f.header.getCompanyId());
        assertEquals(W,f.header.getWarehouseId());
        assertEquals(I,f.header.getItemId());
        assertEquals(L,f.header.getLotId());
        assertEquals(source,f.header.getSourceLocationId());
        assertEquals(D,f.header.getTargetLocationId());

        assertEquals(Q,f.header.getQuantity());

        assertEquals(701L,f.header.getOutMovementId());
        assertEquals(702L,f.header.getInMovementId());

        assertEquals(L,f.out.getLotId());
        assertEquals(L,f.in.getLotId());

        assertEquals(source,f.out.getLocationId());
        assertEquals(D,f.in.getLocationId());

        assertEquals(b(totalCost),f.out.getTotalCost());
        assertEquals(b(totalCost),f.in.getTotalCost());

        assertEquals(allocations,f.targets.size());
        assertEquals(allocations,f.consumed.size());
        assertEquals(allocations,f.linked.size());

        verify(f.tr,times(2)).saveAndFlush(any());

        for(int i=0;i<allocations;i++) {

            var target=f.targets.get(i);
            var consumption=f.consumed.get(i);
            var allocation=f.linked.get(i);

            assertEquals(L,target.getLotId());
            assertEquals(D,target.getLocationId());

            assertEquals(
                f.header.getInMovementId(),
                target.getSourceMovementId());

            assertEquals(
                f.header.getOutMovementId(),
                consumption.getOutMovementId());

            assertEquals(
                consumption.getLayerId(),
                allocation.getSourceLayerId());

            assertEquals(
                target.getId(),
                allocation.getTargetLayerId());

            assertEquals(
                target.getOriginalQty(),
                allocation.getAllocatedQty());

            assertEquals(
                target.getOriginalQty(),
                target.getRemainingQty());

            assertEquals(
                consumption.getConsumedQty(),
                allocation.getAllocatedQty());

            assertEquals(
                target.getUnitCost(),
                allocation.getUnitCost());

            assertEquals(
                consumption.getUnitCost(),
                allocation.getUnitCost());

            assertEquals(
                target.getLayerDate(),
                allocation.getLayerDate());

            assertFalse(target.isClosed());
        }
    }

    @Test
    void LPE_01_newLotPostingReachesWriter() {

        var f=newCoordinator(S);

        Long result=assertDoesNotThrow(
            ()->f.postV14(L,S));

        assertEquals(700L,result);

        verifyNewPosting(f,S);
    }

    @Test
    void LPE_02_unlocatedLotReachesWriter() {

        var f=newCoordinator(null);

        Long result=assertDoesNotThrow(
            ()->f.postV14(L,null));

        assertEquals(700L,result);

        verifyNewPosting(f,null);
    }

    @Test
    void LPE_03_matchingLotReplayReturnsExistingId() {

        var f=new
            InventoryLocationTransferCoordinatorV14IntegrationTest.F();

        var existing=f.existing(L);

        // Il replay non deve rivalidare il tracking
        // corrente di un trasferimento gia POSTED.

        doThrow(new BusinessException(
            "Tracking corrente non disponibile."))
            .when(f.validator)
            .validateNewPosting(T, C,I,L);

        Long result=assertDoesNotThrow(
            ()->f.postV14(L,S));

        assertEquals(700L,result);

        verify(f.evidence)
            .verifyPostedCompleteness(existing);

        verifyNoInteractions(f.validator,f.writer);

        verifyCoordinatorNoWrites(f);
    }

    @Test
    void LPE_04_replayRequiresValidPersistedEvidence() {

        var f=new
            InventoryLocationTransferCoordinatorV14IntegrationTest.F();

        var existing=f.existing(L);

        var expected=new BusinessException(
            "LPE_EVIDENCE_REJECTED");

        doThrow(expected).when(f.evidence)
            .verifyPostedCompleteness(existing);

        var actual=assertThrows(
            BusinessException.class,
            ()->f.postV14(L,S));

        assertSame(
            expected,actual,actual.getMessage());

        verify(f.evidence)
            .verifyPostedCompleteness(existing);

        verifyNoInteractions(f.validator,f.writer);

        verifyCoordinatorNoWrites(f);
    }

    @Test
    void LPE_05_differentLotCannotReplay() {

        var f=new
            InventoryLocationTransferCoordinatorV14IntegrationTest.F();

        f.existing(L);

        var error=assertThrows(
            BusinessException.class,
            ()->f.postV14(301L,S));

        assertTrue(
            error.getMessage().contains(
                "parametri differenti"));

        verifyNoInteractions(
            f.validator,f.evidence,f.writer);

        verifyCoordinatorNoWrites(f);
    }

    @Test
    void LPE_06_singleLayerCompletesPosting() {

        var factory=new F();

        var source=factory.layer(
            801L,L,S,"10.000","5.2000",OLD);

        var f=writer(S,List.of(source));

        assertEquals(
            700L,
            assertDoesNotThrow(
                ()->f.write(L,S)));

        assertPosted(f,S,1,"36.4000");

        assertEquals(
            b("3.000"),source.getRemainingQty());

        assertFalse(source.isClosed());

        assertEquals(
            b("10.000"),source.getOriginalQty());

        assertEquals(
            b("7.000"),f.targets.get(0).getOriginalQty());

        assertEquals(
            OLD,f.targets.get(0).getLayerDate());

        assertEquals(
            b("5.2000"),f.targets.get(0).getUnitCost());
    }

    @Test
    void LPE_07_multipleLayersPreserveFifoCosts() {

        var factory=new F();

        var a=factory.layer(
            801L,L,S,"4.000","5.2000",OLD);

        var z=factory.layer(
            802L,L,S,"8.000","5.8000",OLD.plusDays(1));

        var f=writer(S,List.of(a,z));

        assertEquals(
            700L,
            assertDoesNotThrow(
                ()->f.write(L,S)));

        assertPosted(f,S,2,"38.2000");

        assertEquals(
            b("0.000"),a.getRemainingQty());

        assertTrue(a.isClosed());

        assertEquals(
            b("5.000"),z.getRemainingQty());

        assertFalse(z.isClosed());

        assertEquals(
            b("4.000"),f.targets.get(0).getOriginalQty());

        assertEquals(
            b("3.000"),f.targets.get(1).getOriginalQty());

        assertEquals(
            b("5.2000"),f.targets.get(0).getUnitCost());

        assertEquals(
            b("5.8000"),f.targets.get(1).getUnitCost());

        assertEquals(
            OLD,f.targets.get(0).getLayerDate());

        assertEquals(
            OLD.plusDays(1),f.targets.get(1).getLayerDate());

        assertEquals(
            b("20.8000"),f.consumed.get(0).getTotalCost());

        assertEquals(
            b("17.4000"),f.consumed.get(1).getTotalCost());

        assertEquals(
            801L,f.linked.get(0).getSourceLayerId());

        assertEquals(
            802L,f.linked.get(1).getSourceLayerId());
    }

    @Test
    void LPE_08_unlocatedLotCompletesPosting() {

        var factory=new F();

        var source=factory.layer(
            801L,L,null,"10.000","5.2000",OLD);

        var f=writer(null,List.of(source));

        assertEquals(
            700L,
            assertDoesNotThrow(
                ()->f.write(L,null)));

        assertPosted(f,null,1,"36.4000");

        verify(f.lr)
            .findOpenLayersByExactLotContextForUpdate(
                T,C,W,null,I,L);

        assertEquals(
            b("3.000"),source.getRemainingQty());
    }

    @Test
    void LPE_09_unusedLayersRemainUnchanged() {

        var factory=new F();

        var a=factory.layer(
            801L,L,S,"4.000","5.2000",OLD);

        var z=factory.layer(
            802L,L,S,"8.000","5.8000",OLD.plusDays(1));

        var unused=factory.layer(
            803L,L,S,"5.000","9.0000",OLD.plusDays(2));

        var f=writer(S,List.of(a,z,unused));

        assertEquals(
            700L,
            assertDoesNotThrow(
                ()->f.write(L,S)));

        assertPosted(f,S,2,"38.2000");

        assertEquals(
            b("5.000"),unused.getRemainingQty());

        assertFalse(unused.isClosed());

        verify(f.lr,never()).save(same(unused));

        assertTrue(f.linked.stream().noneMatch(
            x->Long.valueOf(803L)
                .equals(x.getSourceLayerId())));
    }

    @Test
    void LPE_10_foreignLotCannotEnterFifoPlan() {

        var f=new F();

        var a=f.layer(
            801L,L,S,"10.000","5.2000",OLD);

        var other=f.layer(
            802L,301L,S,"10.000","6.0000",
            OLD.plusDays(1));

        f.prepare(S,List.of(a,other));

        assertThrows(
            BusinessException.class,
            ()->f.write(L,S));

        assertEquals(
            b("10.000"),a.getRemainingQty());

        assertEquals(
            b("10.000"),other.getRemainingQty());

        f.noWrites();
    }

    @Test
    void LPE_11_lotMutationFailsFinalReconciliation() {

        var f=new
            InventoryLocationTransferWriterEvidenceTest.EvidenceFixture();

        var a=f.layer(
            801L,L,S,"10.000","5.2000",OLD);

        f.prepare(S,List.of(a));
        f.persistence(S);

        f.mutateSourceDuringPosting(
            a,x->x.setLotId(301L));

        var error=assertThrows(
            BusinessException.class,
            ()->f.write(L,S));

        // Prima della rimozione del gate questo test
        // deve fallire esplicitamente per il blocco,
        // non risultare falsamente GREEN.

        assertNotEquals(
            WRITER_GATE,
            error.getMessage(),
            error.getMessage());

        assertEquals("POSTED",f.header.getStatus());

        assertEquals(
            List.of("PENDING"),f.statuses);

        assertEquals(1,f.targets.size());
        assertEquals(1,f.consumed.size());
        assertEquals(1,f.linked.size());

        verify(f.tr,times(1)).saveAndFlush(any());

        // Il tentativo di commit deve essere respinto.
        assertThrows(
            BusinessException.class,
            ()->beforeCommit());
    }

    @Test
    void LPE_12_completedLotPermitsBeforeCommit() {

        var factory=new F();

        var a=factory.layer(
            801L,L,S,"10.000","5.2000",OLD);

        var f=writer(S,List.of(a));

        assertEquals(
            700L,
            assertDoesNotThrow(
                ()->f.write(L,S)));

        assertPosted(f,S,1,"36.4000");

        // Controllo diretto del callback applicativo.
        // Il ciclo Spring completo e gia certificato
        // dai test ATM-07..25.
        assertDoesNotThrow(
            ()->beforeCommit());
    }
}
