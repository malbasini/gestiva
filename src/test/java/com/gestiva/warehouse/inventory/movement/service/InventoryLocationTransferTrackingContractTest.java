package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import org.junit.jupiter.api.Test;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

 /**
  * GESTIVA ERP V2 - OBS-08.
  *
  * Contratti tracking LOT e confini transazionali.
  * Repository simulati: nessun database o Spring context.
  */
class InventoryLocationTransferTrackingContractTest {

    private static final String VALIDATOR_CLASS =
            "com.gestiva.warehouse.inventory.movement.service."
            + "InventoryLocationTransferTrackingValidator";

    private static final Long TENANT = 2L;
    private static final Long COMPANY = 4L;
    private static final Long ITEM = 20L;
    private static final Long LOT = 100L;

    private static final Long OTHER_TENANT = 3L;
    private static final Long OTHER_ITEM = 21L;

    private static final LocalDate MOVEMENT_DATE =
            LocalDate.of(2026, 12, 3);

    private final ItemRepository items =
            mock(ItemRepository.class);

    private final InventoryLotRepository lots =
            mock(InventoryLotRepository.class);

    private static Class<?> validatorClass() {

        try {

            return Class.forName(VALIDATOR_CLASS);

        } catch (ClassNotFoundException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: TRACKING_VALIDATOR",
                    ex
            );
        }
    }

    private static Method validatorMethod() {

        try {

            return validatorClass().getMethod(
                    "validateNewPosting",
                    Long.class,
                    Long.class,
                    Long.class,
                    Long.class
            );

        } catch (NoSuchMethodException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: TRACKING_METHOD",
                    ex
            );
        }
    }

    private Object validator() {

        try {

            return validatorClass()
                    .getConstructor(
                            ItemRepository.class,
                            InventoryLotRepository.class
                    )
                    .newInstance(items, lots);

        } catch (InvocationTargetException ex) {

            throw new AssertionError(
                    "UNEXPECTED_VALIDATOR_CONSTRUCTOR_FAILURE",
                    ex.getCause()
            );

        } catch (ReflectiveOperationException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: TRACKING_CONSTRUCTOR",
                    ex
            );
        }
    }

    private void validate(
            Long tenant,
            Long item,
            Long lot) {

        Method method = validatorMethod();

        try {

            method.invoke(
                    validator(),
                    tenant, COMPANY,
                    item,
                    lot
            );

        } catch (InvocationTargetException ex) {

            Throwable cause = ex.getCause();

            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }

            if (cause instanceof Error error) {
                throw error;
            }

            throw new AssertionError(
                    "UNEXPECTED_CHECKED_EXCEPTION",
                    cause
            );

        } catch (ReflectiveOperationException ex) {

            throw new AssertionError(
                    "REFLECTION_INVOCATION_ERROR",
                    ex
            );
        }
    }

    private Item item(
            Long tenant,
            Long id,
            InventoryTrackingType tracking,
            boolean active,
            boolean stockTracked) {

        Item item = mock(Item.class);

        when(item.getId()).thenReturn(id);
        when(item.getTenantId()).thenReturn(tenant);

        when(item.getTrackingType()).thenReturn(tracking);
        when(item.isActive()).thenReturn(active);
        when(item.isTrackStock()).thenReturn(stockTracked);

        return item;
    }

    private Item configuredItem(
            InventoryTrackingType tracking) {

        Item item = item(
                TENANT,
                ITEM,
                tracking,
                true,
                true
        );

        when(items.findByTenantIdAndIdForUpdate(TENANT, ITEM))
                .thenReturn(Optional.of(item));

        return item;
    }

    private InventoryLot lot(
            Long tenant,
            Item item,
            boolean active,
            LocalDate expiration) {

        InventoryLot lot = mock(InventoryLot.class);

        when(lot.getId()).thenReturn(LOT);
        when(lot.getCompanyId()).thenReturn(COMPANY);
        when(lot.getTenantId()).thenReturn(tenant);
        when(lot.getItem()).thenReturn(item);
        when(lot.isActive()).thenReturn(active);

        when(lot.getExpirationDate())
                .thenReturn(expiration);

        return lot;
    }

    private void repositoryReturns(
            InventoryLot lot) {

        when(lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                TENANT,
                COMPANY,
                ITEM,
                LOT
        )).thenReturn(Optional.of(lot));
    }

    private void reject(
            Long tenant,
            Long item,
            Long lot) {

        validatorMethod();

        assertThrows(
                BusinessException.class,
                () -> validate(tenant, item, lot)
        );
    }

    @Test
    void VAL_01_validatorContractMustExist() {

        assertEquals(
                void.class,
                validatorMethod().getReturnType()
        );

        assertNotNull(validator());

        verifyNoInteractions(items, lots);
    }

    @Test
    void VAL_02_noneWithoutLotIsAccepted() {

        configuredItem(InventoryTrackingType.NONE);

        assertDoesNotThrow(
                () -> validate(TENANT, ITEM, null)
        );

        verify(items, atLeastOnce())
                .findByTenantIdAndIdForUpdate(TENANT, ITEM);

        verifyNoInteractions(lots);
    }

    @Test
    void VAL_03_noneWithLotIsRejected() {

        configuredItem(InventoryTrackingType.NONE);

        reject(TENANT, ITEM, LOT);

        verifyNoInteractions(lots);
    }

    @Test
    void VAL_04_lotWithoutIdentifierIsRejected() {

        configuredItem(InventoryTrackingType.LOT);

        reject(TENANT, ITEM, null);

        verifyNoInteractions(lots);
    }

    @Test
    void VAL_05_validActiveLotIsAcceptedWithScopedLock() {

        Item item = configuredItem(
                InventoryTrackingType.LOT
        );

        repositoryReturns(
                lot(
                        TENANT,
                        item,
                        true,
                        MOVEMENT_DATE.plusDays(30)
                )
        );

        assertDoesNotThrow(
                () -> validate(TENANT, ITEM, LOT)
        );

        var order = inOrder(items, lots);

        order.verify(items)
                .findByTenantIdAndIdForUpdate(TENANT, ITEM);

        order.verify(lots)
                .findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                        TENANT, COMPANY, ITEM, LOT
                );

        verifyNoMoreInteractions(lots);
    }

    @Test
    void VAL_06_missingLotIsRejected() {

        configuredItem(InventoryTrackingType.LOT);

        when(lots.findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                TENANT, COMPANY, ITEM, LOT
        )).thenReturn(Optional.empty());

        reject(TENANT, ITEM, LOT);

        verify(lots)
                .findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                        TENANT, COMPANY, ITEM, LOT
                );
    }

    @Test
    void VAL_07_foreignItemLotIsRejectedDefensively() {

        configuredItem(InventoryTrackingType.LOT);

        Item foreignItem = item(
                TENANT,
                OTHER_ITEM,
                InventoryTrackingType.LOT,
                true,
                true
        );

        repositoryReturns(
                lot(TENANT, foreignItem, true, null)
        );

        reject(TENANT, ITEM, LOT);
    }

    @Test
    void VAL_08_foreignTenantLotIsRejectedDefensively() {

        Item item = configuredItem(
                InventoryTrackingType.LOT
        );

        repositoryReturns(
                lot(OTHER_TENANT, item, true, null)
        );

        reject(TENANT, ITEM, LOT);
    }

    @Test
    void VAL_09_inactiveLotIsRejected() {

        Item item = configuredItem(
                InventoryTrackingType.LOT
        );

        repositoryReturns(
                lot(TENANT, item, false, null)
        );

        reject(TENANT, ITEM, LOT);
    }

    @Test
    void VAL_10_expiredActiveLotMayBePhysicallyTransferred() {

        Item item = configuredItem(
                InventoryTrackingType.LOT
        );

        repositoryReturns(
                lot(
                        TENANT,
                        item,
                        true,
                        LocalDate.of(2020, 1, 1)
                )
        );

        assertDoesNotThrow(
                () -> validate(TENANT, ITEM, LOT)
        );

        verify(lots)
                .findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                        TENANT, COMPANY, ITEM, LOT
                );
    }

    @Test
    void VAL_11_serialTrackingIsNotEnabled() {

        configuredItem(InventoryTrackingType.SERIAL);

        reject(TENANT, ITEM, null);
        reject(TENANT, ITEM, LOT);

        verifyNoInteractions(lots);
    }

    @Test
    void VAL_12_missingItemIsRejected() {

        when(items.findByTenantIdAndIdForUpdate(TENANT, ITEM))
                .thenReturn(Optional.empty());

        reject(TENANT, ITEM, LOT);

        verifyNoInteractions(lots);
    }

    @Test
    void VAL_13_inactiveItemIsRejected() {

        Item item = item(
                TENANT,
                ITEM,
                InventoryTrackingType.LOT,
                false,
                true
        );

        when(items.findByTenantIdAndIdForUpdate(TENANT, ITEM))
                .thenReturn(Optional.of(item));

        reject(TENANT, ITEM, LOT);

        verifyNoInteractions(lots);
    }

    @Test
    void VAL_14_nonStockItemIsRejected() {

        Item item = item(
                TENANT,
                ITEM,
                InventoryTrackingType.NONE,
                true,
                false
        );

        when(items.findByTenantIdAndIdForUpdate(TENANT, ITEM))
                .thenReturn(Optional.of(item));

        reject(TENANT, ITEM, null);

        verifyNoInteractions(lots);
    }

    @Test
    void VAL_15_invalidIdentifiersStopBeforeRepositories() {

        reject(null, ITEM, LOT);
        reject(0L, ITEM, LOT);
        reject(-1L, ITEM, LOT);

        reject(TENANT, null, LOT);
        reject(TENANT, 0L, LOT);
        reject(TENANT, -1L, LOT);

        reject(TENANT, ITEM, 0L);
        reject(TENANT, ITEM, -1L);

        verifyNoInteractions(items, lots);
    }

    @Test
    void VAL_16_nullTrackingIsRejected() {

        configuredItem(null);

        reject(TENANT, ITEM, null);

        verifyNoInteractions(lots);
    }

    private static Method postingMethod(
            Class<?> type,
            String methodName,
            boolean lotAware) {

        Class<?>[] parameters = lotAware
                ? new Class<?>[] {
                    Long.class, // tenant
                    Long.class, // company
                    Long.class, // warehouse
                    Long.class, // item
                    Long.class, // lot
                    Long.class, // source
                    Long.class, // target
                    BigDecimal.class,
                    LocalDate.class,
                    String.class,
                    String.class
                }
                : new Class<?>[] {
                    Long.class,
                    Long.class,
                    Long.class,
                    Long.class,
                    Long.class,
                    Long.class,
                    BigDecimal.class,
                    LocalDate.class,
                    String.class,
                    String.class
                };

        try {

            return type.getMethod(
                    methodName, parameters
            );

        } catch (NoSuchMethodException ex) {

            throw new AssertionError(
                    "RED_CONTRACT_MISSING: "
                    + type.getSimpleName()
                    + "." + methodName
                    + (lotAware ? "_LOT" : "_LEGACY"),
                    ex
            );
        }
    }

    private static void transactionContract(
            Method method,
            Propagation expectedPropagation) {

        assertEquals(
                Long.class,
                method.getReturnType()
        );

        Transactional transaction =
                method.getAnnotation(Transactional.class);

        assertNotNull(
                transaction,
                "Confine transazionale esplicito assente"
        );

        assertEquals(
                expectedPropagation,
                transaction.propagation()
        );

        assertFalse(transaction.readOnly());

        assertTrue(
                Arrays.asList(transaction.rollbackFor())
                        .contains(Exception.class),
                "Rollback per Exception obbligatorio"
        );
    }

    @Test
    void TX_01_coordinatorLotAndLegacyAreRequired() {

        Class<?> type =
                InventoryLocationTransferAtomicPostingCoordinator.class;

        transactionContract(
                postingMethod(type, "post", false),
                Propagation.REQUIRED
        );

        transactionContract(
                postingMethod(type, "post", true),
                Propagation.REQUIRED
        );
    }

    @Test
    void TX_02_writerLotAndLegacyAreMandatory() {

        Class<?> type =
                InventoryLocationTransferAtomicPostingWriter.class;

        transactionContract(
                postingMethod(type, "write", false),
                Propagation.MANDATORY
        );

        transactionContract(
                postingMethod(type, "write", true),
                Propagation.MANDATORY
        );
    }
}
