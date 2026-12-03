package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.inventory.movement.entity.*;
import com.gestiva.warehouse.inventory.valuation.entity.*;

import org.junit.jupiter.api.Test;

import java.lang.reflect.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class InventoryLocationTransferLotEvidenceContractTest {

    static final Long T=2L, C=1L, W=10L, I=20L;
    static final Long S=30L, D=31L, L=100L;
    static final Long TR=700L, OUT=701L, IN=702L;
    static final Long SRC=801L, DST=802L;

    static final LocalDate DATE=LocalDate.of(2026,12,3);
    static final LocalDate OLD=LocalDate.of(2026,11,1);

    static final BigDecimal Q=b("4.000");
    static final BigDecimal COST=b("5.2000");
    static final BigDecimal TOTAL=b("20.8000");

    static BigDecimal b(String s) {
        return new BigDecimal(s);
    }

    static Method contract() {
        try {
            return InventoryLocationTransferPostedCompletenessVerifier.class
                .getMethod("verify",
                    InventoryLocationTransfer.class,
                    InventoryMovement.class,
                    InventoryMovement.class,
                    List.class,List.class,List.class,List.class);
        } catch(NoSuchMethodException e) {
            throw new AssertionError(
                "RED_CONTRACT_MISSING: LOT_EVIDENCE_OVERLOAD",e);
        }
    }

    static class F {

        final InventoryLocationTransfer header=
            new InventoryLocationTransfer();

        final InventoryMovement out=new InventoryMovement();
        final InventoryMovement in=new InventoryMovement();

        final InventoryLayer source=new InventoryLayer();
        final InventoryLayer target=new InventoryLayer();

        final InventoryLayerConsumption consumption=
            new InventoryLayerConsumption();

        final InventoryLocationTransferAllocation allocation=
            new InventoryLocationTransferAllocation();

        final List<InventoryLayer> sources=new ArrayList<>();
        final List<InventoryLayer> targets=new ArrayList<>();

        F(Long lot) {
            header.setId(TR);
            header.setTenantId(T);
            header.setCompanyId(C);
            header.setWarehouseId(W);
            header.setItemId(I);
            header.setLotId(lot);
            header.setSourceLocationId(S);
            header.setTargetLocationId(D);
            header.setQuantity(Q);
            header.setMovementDate(DATE);
            header.setOperationKey("OBS08-EVIDENCE-001");
            header.setStatus("POSTED");
            header.setOutMovementId(OUT);
            header.setInMovementId(IN);

            movement(out,OUT,S,lot,"OUT");
            movement(in,IN,D,lot,"IN");

            layer(source,SRC,S,lot,600L,"10.000","6.000");
            layer(target,DST,D,lot,IN,"4.000","4.000");

            sources.add(source);
            targets.add(target);

            consumption.setId(900L);
            consumption.setTenantId(T);
            consumption.setCompanyId(C);
            consumption.setWarehouseId(W);
            consumption.setOutMovementId(OUT);
            consumption.setLayerId(SRC);
            consumption.setConsumedQty(Q);
            consumption.setUnitCost(COST);
            consumption.setTotalCost(TOTAL);

            allocation.setId(901L);
            allocation.setTenantId(T);
            allocation.setCompanyId(C);
            allocation.setWarehouseId(W);
            allocation.setTransferId(TR);
            allocation.setSourceLayerId(SRC);
            allocation.setTargetLayerId(DST);
            allocation.setAllocatedQty(Q);
            allocation.setUnitCost(COST);
            allocation.setLayerDate(OLD);
        }

        void movement(InventoryMovement m,Long id,
                      Long loc,Long lot,String type) {
            m.setId(id);
            m.setTenantId(T);
            m.setCompanyId(C);
            m.setWarehouseId(W);
            m.setItemId(I);
            m.setLocationId(loc);
            m.setLotId(lot);
            m.setMovementDate(DATE);
            m.setMovementType(type);
            m.setCausalCode("LOCATION_TRANSFER_"+type);
            m.setReferenceType("LOCATION_TRANSFER");
            m.setReferenceId(TR);
            m.setQuantity(Q);
            m.setUnitCost(COST);
            m.setTotalCost(TOTAL);
            m.setReversed(false);
            m.setReversalOfMovementId(null);
        }

        void layer(InventoryLayer a,Long id,Long loc,
                   Long lot,Long movement,String qty,String remaining) {
            a.setId(id);
            a.setTenantId(T);
            a.setCompanyId(C);
            a.setWarehouseId(W);
            a.setItemId(I);
            a.setLocationId(loc);
            a.setLotId(lot);
            a.setSourceMovementId(movement);
            a.setLayerDate(OLD);
            a.setOriginalQty(b(qty));
            a.setRemainingQty(b(remaining));
            a.setUnitCost(COST);
            a.setClosed(false);
        }

        void verify() {
            try {
                contract().invoke(null,
                    header,out,in,List.of(allocation),
                    List.of(consumption),targets,sources);
            } catch(InvocationTargetException e) {
                if(e.getCause() instanceof RuntimeException r) throw r;
                if(e.getCause() instanceof Error r) throw r;
                throw new AssertionError(e.getCause());
            } catch(ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        void reject() {
            contract();
            assertThrows(BusinessException.class,this::verify);
        }

        void legacy() {
            InventoryLocationTransferPostedCompletenessVerifier.verify(
                header,out,in,List.of(allocation),
                List.of(consumption),targets);
        }
    }

    @Test
    void EVD_01_contract() {
        Method m=contract();
        assertEquals(void.class,m.getReturnType());
        assertTrue(Modifier.isStatic(m.getModifiers()));
    }

    @Test
    void EVD_02_coherentLot() {
        contract();
        assertDoesNotThrow(new F(L)::verify);
    }

    @Test
    void EVD_03_wrongOutLot() {
        var f=new F(L);
        f.out.setLotId(101L);
        f.reject();
    }

    @Test
    void EVD_04_wrongInLot() {
        var f=new F(L);
        f.in.setLotId(null);
        f.reject();
    }

    @Test
    void EVD_05_wrongTargetLot() {
        var f=new F(L);
        f.target.setLotId(101L);
        f.reject();
    }

    @Test
    void EVD_06_wrongSourceLot() {
        var f=new F(L);
        f.source.setLotId(101L);
        f.reject();
    }

    @Test
    void EVD_07_missingSource() {
        var f=new F(L);
        f.sources.clear();
        f.reject();
    }

    @Test
    void EVD_08_duplicateSource() {
        var f=new F(L);
        f.sources.add(f.source);
        f.reject();
    }

    @Test
    void EVD_09_foreignCompanySource() {
        var f=new F(L);
        f.source.setCompanyId(2L);
        f.reject();
    }

    @Test
    void EVD_10_wrongSourceCost() {
        var f=new F(L);
        f.source.setUnitCost(b("5.8000"));
        f.reject();
    }

    @Test
    void EVD_11_wrongSourceDate() {
        var f=new F(L);
        f.source.setLayerDate(OLD.plusDays(1));
        f.reject();
    }

    @Test
    void EVD_12_closedHistoricalSourceIsAllowed() {
        contract();
        var f=new F(L);
        f.source.setRemainingQty(b("0.000"));
        f.source.setClosed(true);
        assertDoesNotThrow(f::verify);
    }

    @Test
    void EVD_13_depletedHistoricalTargetIsAllowed() {
        contract();
        var f=new F(L);
        f.target.setRemainingQty(b("0.000"));
        f.target.setClosed(true);
        assertDoesNotThrow(f::verify);
    }

    @Test
    void EVD_14_coherentNone() {
        contract();
        assertDoesNotThrow(new F(null)::verify);
    }

    @Test
    void EVD_15_legacyCannotAcceptLotWithoutSources() {
        assertDoesNotThrow(new F(null)::legacy);
        var f=new F(L);
        assertThrows(BusinessException.class,f::legacy,
            "RED_LEGACY_EVIDENCE_LOT_BYPASS");
    }

    @Test
    void EVD_16_legacyCannotAcceptLotMovementInNone() {
        assertDoesNotThrow(new F(null)::legacy);
        var f=new F(null);
        f.out.setLotId(L);
        assertThrows(BusinessException.class,f::legacy,
            "RED_LEGACY_MOVEMENT_LOT_BYPASS");
    }
}
