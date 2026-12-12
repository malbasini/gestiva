package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import com.gestiva.warehouse.inventory.movement.entity.*;
import com.gestiva.warehouse.inventory.movement.repository.*;
import com.gestiva.warehouse.inventory.valuation.entity.*;
import com.gestiva.warehouse.inventory.valuation.repository.*;

import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryLocationTransferLotWriterTest {

    @org.junit.jupiter.api.BeforeEach
    void beginAtomicTestTransaction() {
        InventoryLocationTransferAtomicPostingTestSupport.begin();
    }

    @org.junit.jupiter.api.AfterEach
    void rollbackAtomicTestTransaction() {
        InventoryLocationTransferAtomicPostingTestSupport.rollback();
    }


    static final Long T=2L, C=1L, W=5L, I=10L;
    static final Long S=100L, D=200L, L=300L;
    static final LocalDate DATE=LocalDate.of(2026,12,3);
    static final LocalDate OLD=LocalDate.of(2026,11,1);
    static final String KEY="OBS08-WRITER-001";
    static final String NOTES="Collaudo Writer";
    static final BigDecimal Q=b("7.000");

    static BigDecimal b(String s) {
        return new BigDecimal(s);
    }

    static Method contract() {
        try {
            return InventoryLocationTransferAtomicPostingWriter.class
                .getMethod("write",
                    Long.class,Long.class,Long.class,
                    Long.class,Long.class,Long.class,
                    Long.class,BigDecimal.class,
                    LocalDate.class,String.class,String.class);
        } catch(NoSuchMethodException e) {
            throw new AssertionError(
                "RED_CONTRACT_MISSING: LOT_WRITER_OVERLOAD",e);
        }
    }

    static class F {
        final WarehouseRepository wh=mock(WarehouseRepository.class);
        final InventoryLocationTransferRepository tr=
            mock(InventoryLocationTransferRepository.class);
        final InventoryLocationTransferAllocationRepository ar=
            mock(InventoryLocationTransferAllocationRepository.class);
        final InventoryLayerRepository lr=mock(InventoryLayerRepository.class);
        final InventoryLayerConsumptionRepository cr=
            mock(InventoryLayerConsumptionRepository.class);
        final InventoryMovementRepository mr=mock(InventoryMovementRepository.class);
        final InventoryMovementService ms=mock(InventoryMovementService.class);
        final InventoryLocationTransferTrackingValidator val=
            mock(InventoryLocationTransferTrackingValidator.class);

        final List<InventoryLayer> targets=new ArrayList<>();
        final List<InventoryLayerConsumption> consumed=new ArrayList<>();
        final List<InventoryLocationTransferAllocation> linked=new ArrayList<>();
        final List<String> statuses=new ArrayList<>();

        InventoryLocationTransfer header;
        InventoryMovement out,in;

        InventoryLocationTransferAtomicPostingWriter writer() {
            contract();
            try {
                return InventoryLocationTransferAtomicPostingWriter.class
                    .getConstructor(
                        WarehouseRepository.class,
                        InventoryLocationTransferRepository.class,
                        InventoryLocationTransferAllocationRepository.class,
                        InventoryLayerRepository.class,
                        InventoryLayerConsumptionRepository.class,
                        InventoryMovementRepository.class,
                        InventoryMovementService.class,
                        InventoryLocationTransferTrackingValidator.class)
                    .newInstance(wh,tr,ar,lr,cr,mr,ms,val);
            } catch(ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        InventoryLayer layer(Long id,Long lot,Long loc,
                             String qty,String cost,LocalDate date) {
            var a=new InventoryLayer();
            a.setId(id);
            a.setTenantId(T); a.setCompanyId(C);
            a.setWarehouseId(W); a.setItemId(I);
            a.setLotId(lot); a.setLocationId(loc);
            a.setSourceMovementId(id+1000L);
            a.setLayerDate(date);
            a.setOriginalQty(b(qty));
            a.setRemainingQty(b(qty));
            a.setUnitCost(b(cost));
            a.setClosed(false);
            return a;
        }

        void prepare(Long loc,List<InventoryLayer> layers) {
            try {
                var m=WarehouseRepository.class.getMethod(
                    "findByTenantAndCompanyAndIdForUpdate",
                    Long.class,Long.class,Long.class);
                var p=(ParameterizedType)m.getGenericReturnType();
                var entity=(Class<?>)p.getActualTypeArguments()[0];
                doReturn(Optional.of(mock(entity))).when(wh)
                    .findByTenantAndCompanyAndIdForUpdate(T,C,W);
            } catch(ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            when(tr.findByTenantIdAndCompanyIdAndOperationKey(T,C,KEY))
                .thenReturn(Optional.empty());
            when(lr.findOpenLayersByExactLotContextForUpdate(T,C,W,loc,I,L))
                .thenReturn(layers);
        }

        InventoryMovement movement(Long id,Long loc,String type) {
            var m=new InventoryMovement();
            m.setId(id);
            m.setTenantId(T); m.setCompanyId(C);
            m.setWarehouseId(W); m.setItemId(I);
            m.setLocationId(loc); m.setLotId(L);
            m.setMovementDate(DATE);
            m.setMovementType(type);
            m.setCausalCode("LOCATION_TRANSFER_"+type);
            m.setReferenceType("LOCATION_TRANSFER");
            m.setReferenceId(700L);
            m.setQuantity(Q);
            m.setReversed(false);
            return m;
        }

        void persistence(Long loc) {
            when(tr.saveAndFlush(any(InventoryLocationTransfer.class)))
                .thenAnswer(a->{
                    header=a.getArgument(0);
                    statuses.add(header.getStatus());
                    header.setId(700L);
                    return header;
                });

            doAnswer(InventoryLocationTransferAtomicPostingTestSupport.movementAnswer(701L)).when(ms).registerLocationTransferMovement(
                T,C,W,loc,I,L,DATE,"OUT",Q,null,700L,NOTES);

            doAnswer(InventoryLocationTransferAtomicPostingTestSupport.movementAnswer(702L)).when(ms).registerLocationTransferMovement(
                eq(T),eq(C),eq(W),eq(D),eq(I),eq(L),eq(DATE),
                eq("IN"),eq(Q),any(BigDecimal.class),
                eq(700L),eq(NOTES));

            out=movement(701L,loc,"OUT");
            in=movement(702L,D,"IN");

            when(mr.findByTenantIdAndCompanyIdAndId(T,C,701L))
                .thenReturn(Optional.of(out));
            when(mr.findByTenantIdAndCompanyIdAndId(T,C,702L))
                .thenReturn(Optional.of(in));

            when(mr.save(any(InventoryMovement.class)))
                .thenAnswer(a->a.getArgument(0));
            when(lr.save(any(InventoryLayer.class)))
                .thenAnswer(a->a.getArgument(0));

            when(lr.saveAndFlush(any(InventoryLayer.class)))
                .thenAnswer(a->{
                    InventoryLayer x=a.getArgument(0);
                    x.setId(900L+targets.size());
                    targets.add(x);
                    return x;
                });

            when(cr.save(any(InventoryLayerConsumption.class)))
                .thenAnswer(a->{
                    InventoryLayerConsumption x=a.getArgument(0);
                    x.setId(1000L+consumed.size());
                    consumed.add(x);
                    return x;
                });

            when(ar.save(any(InventoryLocationTransferAllocation.class)))
                .thenAnswer(a->{
                    InventoryLocationTransferAllocation x=a.getArgument(0);
                    x.setId(1100L+linked.size());
                    linked.add(x);
                    return x;
                });
        }

        Long write(Long lot,Long loc) {
            try {
                return (Long)contract().invoke(writer(),
                    T,C,W,I,lot,loc,D,Q,DATE,NOTES,KEY);
            } catch(InvocationTargetException e) {
                if(e.getCause() instanceof RuntimeException r) throw r;
                if(e.getCause() instanceof Error r) throw r;
                throw new AssertionError(e.getCause());
            } catch(ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        BusinessException reject(Long lot,Long loc) {
            contract();
            return assertThrows(BusinessException.class,
                ()->write(lot,loc));
        }

        void noWrites() {
            verify(tr,never()).saveAndFlush(any());
            verify(lr,never()).save(any(InventoryLayer.class));
            verify(lr,never()).saveAndFlush(any(InventoryLayer.class));
            verifyNoInteractions(ar,cr,mr,ms);
        }

        void posted(Long result) {
            assertEquals(700L,result);
            assertEquals(List.of("PENDING","POSTED"),statuses);
            assertEquals("POSTED",header.getStatus());
            assertEquals(L,header.getLotId());
            assertEquals(701L,header.getOutMovementId());
            assertEquals(702L,header.getInMovementId());

            verify(tr,times(2)).saveAndFlush(any());

            assertDoesNotThrow(
                ()->InventoryLocationTransferAtomicPostingTestSupport
                        .beforeCommit());
        }
    }

    @Test
    void WRT_01_contract() {
        assertEquals(Long.class,contract().getReturnType());
    }

    @Test
    void WRT_02_invalidLot() {
        var f=new F();
        f.reject(0L,S);
        f.reject(-1L,S);
        verifyNoInteractions(f.wh,f.tr,f.lr,f.val,f.mr,f.ms,f.ar,f.cr);
    }

    @Test
    void WRT_03_lockOrder() {
        var f=new F();
        f.prepare(S,List.of());
        f.reject(L,S);
        var order=inOrder(f.wh,f.tr,f.val,f.lr);
        order.verify(f.wh).findByTenantAndCompanyAndIdForUpdate(T,C,W);
        order.verify(f.tr).findByTenantIdAndCompanyIdAndOperationKey(T,C,KEY);
        order.verify(f.val).validateNewPosting(T, C,I,L);
        order.verify(f.lr).findOpenLayersByExactLotContextForUpdate(T,C,W,S,I,L);
        f.noWrites();
    }

    @Test
    void WRT_04_trackingFailure() {
        var f=new F();
        f.prepare(S,List.of());
        doThrow(new BusinessException("Lotto non valido."))
            .when(f.val).validateNewPosting(T, C,I,L);
        assertEquals("Lotto non valido.",f.reject(L,S).getMessage());
        verifyNoInteractions(f.lr);
        f.noWrites();
    }

    @Test
    void WRT_05_insufficientStock() {
        var f=new F();
        var a=f.layer(801L,L,S,"6.000","5.2000",OLD);
        f.prepare(S,List.of(a));
        f.reject(L,S);
        assertEquals(b("6.000"),a.getRemainingQty());
        f.noWrites();
    }

    @Test
    void WRT_06_wrongLot() {
        var f=new F();
        var a=f.layer(801L,L,S,"10.000","5.2000",OLD);
        var z=f.layer(802L,301L,S,"10.000","6.0000",OLD.plusDays(1));
        f.prepare(S,List.of(a,z));
        f.reject(L,S);
        assertEquals(b("10.000"),a.getRemainingQty());
        assertEquals(b("10.000"),z.getRemainingQty());
        f.noWrites();
    }

    @Test
    void WRT_07_fifoEvidence() {
        var f=new F();
        var a=f.layer(801L,L,S,"4.000","5.2000",OLD);
        var z=f.layer(802L,L,S,"8.000","5.8000",OLD.plusDays(1));
        f.prepare(S,List.of(a,z));
        f.persistence(S);
        f.posted(f.write(L,S));
        assertEquals(L,f.header.getLotId());
        assertEquals(b("0.000"),a.getRemainingQty());
        assertTrue(a.isClosed());
        assertEquals(b("5.000"),z.getRemainingQty());
        assertFalse(z.isClosed());
        assertEquals(2,f.targets.size());
        assertEquals(2,f.consumed.size());
        assertEquals(2,f.linked.size());
        assertEquals(L,f.targets.get(0).getLotId());
        assertEquals(L,f.targets.get(1).getLotId());
        assertEquals(OLD,f.targets.get(0).getLayerDate());
        assertEquals(OLD.plusDays(1),f.targets.get(1).getLayerDate());
        assertEquals(b("5.2000"),f.targets.get(0).getUnitCost());
        assertEquals(b("5.8000"),f.targets.get(1).getUnitCost());
        assertEquals(b("4.000"),f.targets.get(0).getOriginalQty());
        assertEquals(b("3.000"),f.targets.get(1).getOriginalQty());
        assertEquals(L,f.out.getLotId());
        assertEquals(L,f.in.getLotId());
        assertEquals(b("38.2000"),f.out.getTotalCost());
        assertEquals(b("38.2000"),f.in.getTotalCost());
        assertEquals(b("20.8000"),f.consumed.get(0).getTotalCost());
        assertEquals(b("17.4000"),f.consumed.get(1).getTotalCost());
        verify(f.tr,times(2)).saveAndFlush(any());
    }

    @Test
    void WRT_08_unlocatedSource() {
        var f=new F();
        f.prepare(null,List.of(
            f.layer(801L,L,null,"10.000","5.2000",OLD)));
        f.persistence(null);
        f.posted(f.write(L,null));
        assertNull(f.header.getSourceLocationId());
        assertNull(f.out.getLocationId());
        assertEquals(D,f.targets.get(0).getLocationId());
        assertEquals(L,f.targets.get(0).getLotId());
        verify(f.lr).findOpenLayersByExactLotContextForUpdate(T,C,W,null,I,L);
    }

    @Test
    void WRT_09_inconsistentMovement() {
        var f=new F();
        var a=f.layer(801L,L,S,"10.000","5.2000",OLD);
        f.prepare(S,List.of(a));
        f.persistence(S);
        f.in.setLotId(301L);
        assertTrue(f.reject(L,S).getMessage().contains(
            "Lotto dei movimenti incoerente"));
        assertEquals(b("10.000"),a.getRemainingQty());
        verify(f.lr,never()).save(any(InventoryLayer.class));
        verify(f.lr,never()).saveAndFlush(any(InventoryLayer.class));
        verifyNoInteractions(f.ar,f.cr);
    }

    @Test
    void WRT_10_completionGate() {
        var f=new F();
        f.prepare(S,List.of(
            f.layer(801L,L,S,"10.000","5.2000",OLD)));
        f.persistence(S);
        f.posted(f.write(L,S));
        verify(f.tr,times(2)).saveAndFlush(any());
        assertEquals(1,f.targets.size());
        assertEquals(1,f.consumed.size());
        assertEquals(1,f.linked.size());
    }
}
