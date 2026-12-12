package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import com.gestiva.warehouse.inventory.movement.entity.*;
import com.gestiva.warehouse.inventory.movement.repository.*;
import com.gestiva.warehouse.inventory.valuation.repository.*;
import com.gestiva.warehouse.inventory.valuation.service.InventoryValuationService;

import org.junit.jupiter.api.Test;

import java.lang.reflect.ParameterizedType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryLocationTransferSecurityTest {

    static final Long T=2L,C=1L,W=5L,I=10L;
    static final Long S=100L,D=200L,L=300L,TR=700L;

    static final LocalDate DATE=LocalDate.of(2026,12,3);
    static final BigDecimal Q=new BigDecimal("7.000");
    static final BigDecimal COST=new BigDecimal("5.2000");

    static class F {

        final InventoryMovementRepository movements =
            mock(InventoryMovementRepository.class);

        final ItemRepository items =
            mock(ItemRepository.class);

        final InventoryLocationValidationService locations =
            mock(InventoryLocationValidationService.class);

        final InventoryValuationService valuation =
            mock(InventoryValuationService.class);

        final WarehouseRepository warehouses =
            mock(WarehouseRepository.class);

        final InventoryLocationTransferRepository transfers =
            mock(InventoryLocationTransferRepository.class);

        final InventoryLocationTransferTrackingValidator validator =
            mock(InventoryLocationTransferTrackingValidator.class);

        final InventoryLocationTransfer header =
            new InventoryLocationTransfer();

        InventoryMovementService legacy() {
            return new InventoryMovementService(
                movements,items,locations,valuation,warehouses);
        }

        InventoryMovementService secure() {
            try {
                return InventoryMovementService.class
                    .getConstructor(
                        InventoryMovementRepository.class,
                        ItemRepository.class,
                        InventoryLocationValidationService.class,
                        InventoryValuationService.class,
                        WarehouseRepository.class,
                        InventoryLocationTransferRepository.class,
                        InventoryLocationTransferTrackingValidator.class
                    ).newInstance(
                        movements,items,locations,valuation,warehouses,
                        transfers,validator
                    );
            } catch(NoSuchMethodException e) {
                throw new AssertionError(
                    "RED_SECURITY_CONTRACT_MISSING",e);
            } catch(ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        void prepare() throws Exception {

            var method=WarehouseRepository.class.getMethod(
                "findByTenantAndCompanyAndIdForUpdate",
                Long.class,Long.class,Long.class);

            var type=(ParameterizedType)method.getGenericReturnType();

            Object warehouse=mock(
                (Class<?>)type.getActualTypeArguments()[0]);

            doReturn(Optional.of(warehouse)).when(warehouses)
                .findByTenantAndCompanyAndIdForUpdate(T,C,W);

            Item item=mock(Item.class);
            when(item.getId()).thenReturn(I);
            when(item.getTenantId()).thenReturn(T);
            when(item.isActive()).thenReturn(true);
            when(item.isTrackStock()).thenReturn(true);
            when(item.getTrackingType())
                .thenReturn(InventoryTrackingType.LOT);

            when(items.findByTenantIdAndId(T,I))
                .thenReturn(Optional.of(item));

            header.setId(TR);
            header.setTenantId(T);
            header.setCompanyId(C);
            header.setWarehouseId(W);
            header.setItemId(I);
            header.setLotId(L);
            header.setSourceLocationId(S);
            header.setTargetLocationId(D);
            header.setMovementDate(DATE);
            header.setQuantity(Q);
            header.setOperationKey("SECURITY-001");
            header.setStatus("PENDING");

            when(transfers.findByTenantIdAndCompanyIdAndId(T,C,TR))
                .thenReturn(Optional.of(header));

            when(movements.save(any(InventoryMovement.class)))
                .thenAnswer(invocation -> {
                    InventoryMovement m=invocation.getArgument(0);
                    m.setId(701L);
                    return m;
                });
        }

        Long post(InventoryMovementService service) {
            return service.registerLocationTransferMovement(
                T,C,W,S,I,L,DATE,"OUT",Q,null,TR,"SECURITY");
        }

        Long authorizedPost(
                InventoryMovementService service) {

            return InventoryLocationTransferAtomicPostingTestSupport
                    .inTransaction(() -> {

                var authorizationHeader =
                        new InventoryLocationTransfer();

                authorizationHeader.setId(TR);
                authorizationHeader.setTenantId(T);
                authorizationHeader.setCompanyId(C);
                authorizationHeader.setWarehouseId(W);
                authorizationHeader.setItemId(I);
                authorizationHeader.setLotId(L);
                authorizationHeader.setSourceLocationId(S);
                authorizationHeader.setTargetLocationId(D);
                authorizationHeader.setMovementDate(DATE);
                authorizationHeader.setQuantity(Q);
                authorizationHeader.setOperationKey(
                        "SECURITY-001");
                authorizationHeader.setStatus("PENDING");

                InventoryLocationTransferAtomicPostingTestSupport
                        .open(authorizationHeader);

                return post(service);
            });
        }

        void noWrites() {
            verify(movements,never()).save(any(InventoryMovement.class));
            verifyNoInteractions(valuation);
        }

        void rejectHeader(Consumer<InventoryLocationTransfer> change)
                throws Exception {

            var service=secure();
            prepare();
            change.accept(header);

            assertThrows(BusinessException.class,()->authorizedPost(service));

            verify(transfers)
                .findByTenantIdAndCompanyIdAndId(T,C,TR);

            noWrites();
        }
    }

    @Test
    void SEC_01_writerWithoutValidatorFailsClosed() {
        var f=new F();

        var allocations=mock(
            InventoryLocationTransferAllocationRepository.class);
        var layers=mock(InventoryLayerRepository.class);
        var consumptions=mock(
            InventoryLayerConsumptionRepository.class);
        var movementService=mock(InventoryMovementService.class);

        var writer=new InventoryLocationTransferAtomicPostingWriter(
            f.warehouses,f.transfers,allocations,layers,
            consumptions,f.movements,movementService);

        assertThrows(BusinessException.class,()->writer.write(
            T,C,W,I,S,D,Q,DATE,"SECURITY","SECURITY-001"));

        verifyNoInteractions(
            f.warehouses,f.transfers,allocations,layers,
            consumptions,f.movements,movementService);
    }

    @Test
    void SEC_02_movementWithoutSecurityDependenciesFailsClosed()
            throws Exception {

        var f=new F();
        f.prepare();

        assertThrows(BusinessException.class,
            ()->f.post(f.legacy()),"RED_MOVEMENT_SECURITY_BYPASS");

        f.noWrites();
    }

    @Test
    void SEC_03_genericWarehouseTransferReferenceRejected()
            throws Exception {

        var f=new F();
        f.prepare();

        assertThrows(BusinessException.class,
            ()->f.legacy().registerMovement(
                T,C,W,S,I,DATE,"OUT","ORDINARY",Q,null,
                "LOCATION_TRANSFER",TR,"SECURITY"),
            "RED_GENERIC_REFERENCE_BYPASS");

        f.noWrites();
    }

    @Test
    void SEC_04_genericCompanyTransferReferenceRejected()
            throws Exception {

        var f=new F();
        f.prepare();

        assertThrows(BusinessException.class,
            ()->f.legacy().registerMovement(
                T,C,I,DATE,"OUT","ORDINARY",Q,null,
                "LOCATION_TRANSFER",TR,"SECURITY"),
            "RED_GENERIC_REFERENCE_BYPASS");

        f.noWrites();
    }

    @Test
    void SEC_05_genericTenantTransferReferenceRejected()
            throws Exception {

        var f=new F();
        f.prepare();

        assertThrows(BusinessException.class,
            ()->f.legacy().registerMovement(
                T,I,DATE,"OUT","ORDINARY",Q,null,
                "LOCATION_TRANSFER",TR,"SECURITY"),
            "RED_GENERIC_REFERENCE_BYPASS");

        f.noWrites();
    }

    @Test
    void SEC_06_genericTransferOutCausalRejected()
            throws Exception {

        var f=new F();
        f.prepare();

        assertThrows(BusinessException.class,
            ()->f.legacy().registerMovement(
                T,C,W,S,I,DATE,"OUT","LOCATION_TRANSFER_OUT",
                Q,null,"ORDINARY",TR,"SECURITY"),
            "RED_GENERIC_CAUSAL_BYPASS");

        f.noWrites();
    }

    @Test
    void SEC_07_genericTransferInCausalRejected()
            throws Exception {

        var f=new F();
        f.prepare();

        assertThrows(BusinessException.class,
            ()->f.legacy().registerMovement(
                T,C,W,D,I,DATE,"IN","LOCATION_TRANSFER_IN",
                Q,COST,"ORDINARY",TR,"SECURITY"),
            "RED_GENERIC_CAUSAL_BYPASS");

        f.noWrites();
    }

    @Test
    void SEC_08_missingTransferRejected() throws Exception {

        var f=new F();
        var service=f.secure();
        f.prepare();

        when(f.transfers.findByTenantIdAndCompanyIdAndId(T,C,TR))
            .thenReturn(Optional.empty());

        assertThrows(BusinessException.class,()->f.authorizedPost(service));

        verify(f.transfers)
            .findByTenantIdAndCompanyIdAndId(T,C,TR);

        f.noWrites();
    }

    @Test
    void SEC_09_nonPendingTransferRejected() throws Exception {
        new F().rejectHeader(h->h.setStatus("POSTED"));
        new F().rejectHeader(h->h.setStatus("CANCELLED"));
    }

    @Test
    void SEC_10_wrongTransferLotRejected() throws Exception {
        new F().rejectHeader(h->h.setLotId(301L));
        new F().rejectHeader(h->h.setLotId(null));
    }

    @Test
    void SEC_11_foreignTransferContextRejected() throws Exception {
        new F().rejectHeader(h->h.setTenantId(99L));
        new F().rejectHeader(h->h.setCompanyId(99L));
        new F().rejectHeader(h->h.setWarehouseId(99L));
        new F().rejectHeader(h->h.setItemId(99L));
        new F().rejectHeader(h->h.setId(999L));
    }

    @Test
    void SEC_12_inconsistentTransferParametersRejected()
            throws Exception {

        new F().rejectHeader(h->h.setSourceLocationId(D));
        new F().rejectHeader(h->h.setQuantity(
            new BigDecimal("6.000")));
        new F().rejectHeader(h->h.setMovementDate(DATE.minusDays(1)));
    }

    @Test
    void SEC_13_trackingValidationCannotBeBypassed()
            throws Exception {

        var f=new F();
        var service=f.secure();
        f.prepare();

        doThrow(new BusinessException("Lotto non valido"))
            .when(f.validator).validateNewPosting(T, C,I,L);

        assertThrows(BusinessException.class,()->f.authorizedPost(service));

        verify(f.validator).validateNewPosting(T, C,I,L);

        f.noWrites();
    }

    @Test
    void SEC_14_duplicateMovementRejected() throws Exception {

        var f=new F();
        var service=f.secure();
        f.prepare();

        when(f.movements
            .existsByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdAndCausalCode(
                T,C,"LOCATION_TRANSFER",TR,"LOCATION_TRANSFER_OUT"))
            .thenReturn(true);

        assertThrows(BusinessException.class,()->f.authorizedPost(service));

        verify(f.movements)
            .existsByTenantIdAndCompanyIdAndReferenceTypeAndReferenceIdAndCausalCode(
                T,C,"LOCATION_TRANSFER",TR,"LOCATION_TRANSFER_OUT");

        f.noWrites();
    }
}
