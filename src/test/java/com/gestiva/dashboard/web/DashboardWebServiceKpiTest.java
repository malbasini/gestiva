package com.gestiva.dashboard.web;

import com.gestiva.accounting.due.repository.PaymentDueRepository;
import com.gestiva.accounting.v2.report.web.IncomeStatementView;
import com.gestiva.accounting.v2.report.web.IncomeStatementWebService;
import com.gestiva.accounting.vat.web.VatSettlementView;
import com.gestiva.accounting.vat.web.VatSettlementWebService;
import com.gestiva.billing.invoice.repository.InvoiceRepository;
import com.gestiva.logistics.ddt.repository.DeliveryNoteRepository;
import com.gestiva.purchasing.invoice.repository.SupplierInvoiceRepository;
import com.gestiva.purchasing.order.repository.PurchaseOrderRepository;
import com.gestiva.purchasing.receipt.repository.GoodsReceiptRepository;
import com.gestiva.sales.order.repository.SalesOrderRepository;
import com.gestiva.sales.quote.repository.QuoteRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.item.repository.ItemRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class DashboardWebServiceKpiTest {

    private static final Long TENANT = 2L;
    private static final Long COMPANY = 5L;

    private static final LocalDate TODAY =
            LocalDate.of(2026, 12, 6);

    private static final LocalDate YEAR_START =
            LocalDate.of(2026, 1, 1);

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private SalesOrderRepository salesOrderRepository;

    @Mock
    private DeliveryNoteRepository deliveryNoteRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private PurchaseOrderRepository purchaseOrderRepository;

    @Mock
    private SupplierInvoiceRepository supplierInvoiceRepository;

    @Mock
    private ItemRepository itemRepository;

    @Mock
    private InventoryMovementRepository inventoryMovementRepository;

    @Mock
    private IncomeStatementWebService incomeStatementWebService;

    @Mock
    private VatSettlementWebService vatSettlementWebService;

    @Mock
    private PaymentDueRepository paymentDueRepository;

    @Mock
    private GoodsReceiptRepository goodsReceiptRepository;

    @InjectMocks
    private DashboardWebService service;

    private IncomeStatementView income(
            String revenue,
            String cost,
            String result) {

        IncomeStatementView view =
                new IncomeStatementView();

        view.setFormattedTotalRevenue(revenue);
        view.setFormattedTotalCost(cost);
        view.setFormattedPeriodResult(result);

        return view;
    }

    private VatSettlementView vat(
            String sales,
            String purchases,
            String balance) {

        VatSettlementView view =
                new VatSettlementView();

        view.setFormattedSalesTaxAmount(sales);
        view.setFormattedPurchaseTaxAmount(purchases);
        view.setFormattedVatBalance(balance);

        return view;
    }

    private void configure(
            IncomeStatementView income,
            VatSettlementView vat) {

        when(invoiceRepository
                .findTop5ByTenantIdAndCompanyIdOrderByInvoiceDateDescIdDesc(
                        TENANT, COMPANY))
                .thenReturn(List.of());

        when(supplierInvoiceRepository
                .findTop5ByTenantIdAndCompanyIdOrderByInvoiceDateDescIdDesc(
                        TENANT, COMPANY))
                .thenReturn(List.of());

        when(inventoryMovementRepository
                .findTop10ByTenantIdAndCompanyIdOrderByMovementDateDescIdDesc(
                        TENANT, COMPANY))
                .thenReturn(List.of());

        when(incomeStatementWebService.build(
                eq(TENANT), eq(COMPANY),
                any(LocalDate.class),
                any(LocalDate.class)))
                .thenReturn(income);

        when(vatSettlementWebService.calculateSettlement(
                eq(TENANT), eq(COMPANY),
                any(LocalDate.class),
                any(LocalDate.class)))
                .thenReturn(vat);
    }

    private void configureValues() {

        configure(
                income("4.500,00", "2.500,00", "2.000,00"),
                vat("990,00", "550,00", "440,00")
        );
    }

    private void verifyPeriod(
            LocalDate from,
            LocalDate to) {

        verify(incomeStatementWebService)
                .build(TENANT, COMPANY, from, to);

        verify(vatSettlementWebService)
                .calculateSettlement(
                        TENANT, COMPANY, from, to);
    }

    @Test
    void KPI_01_periodStartsOnJanuaryFirst() {

        configureValues();

        service.build(TENANT, COMPANY, TODAY);

        verify(incomeStatementWebService).build(
                eq(TENANT), eq(COMPANY),
                eq(YEAR_START), any(LocalDate.class)
        );
    }

    @Test
    void KPI_02_periodEndsOnReferenceDate() {

        configureValues();

        service.build(TENANT, COMPANY, TODAY);

        verify(incomeStatementWebService).build(
                eq(TENANT), eq(COMPANY),
                any(LocalDate.class), eq(TODAY)
        );
    }

    @Test
    void KPI_03_monthChangePreservesAnnualPeriod() {

        configureValues();

        LocalDate november =
                LocalDate.of(2026, 11, 30);

        LocalDate december =
                LocalDate.of(2026, 12, 1);

        service.build(TENANT, COMPANY, november);
        service.build(TENANT, COMPANY, december);

        verifyPeriod(YEAR_START, november);
        verifyPeriod(YEAR_START, december);

        verifyNoMoreInteractions(
                incomeStatementWebService,
                vatSettlementWebService
        );
    }

    @Test
    void KPI_04_vatUpperBoundIsReferenceDate() {

        configureValues();

        service.build(TENANT, COMPANY, TODAY);

        verify(vatSettlementWebService)
                .calculateSettlement(
                        eq(TENANT), eq(COMPANY),
                        any(LocalDate.class),
                        eq(TODAY)
                );
    }

    @Test
    void KPI_05_vatLowerBoundIsYearStart() {

        configureValues();

        service.build(TENANT, COMPANY, TODAY);

        verify(vatSettlementWebService)
                .calculateSettlement(
                        eq(TENANT), eq(COMPANY),
                        eq(YEAR_START),
                        any(LocalDate.class)
                );
    }

    @Test
    void KPI_06_mapsIncomeStatementValues() {

        configureValues();

        DashboardView view =
                service.build(TENANT, COMPANY, TODAY);

        assertEquals(
                "4.500,00",
                view.getFormattedPeriodRevenue());

        assertEquals(
                "2.500,00",
                view.getFormattedPeriodCost());

        assertEquals(
                "2.000,00",
                view.getFormattedPeriodResult());
    }

    @Test
    void KPI_07_mapsSalesVat() {

        configureValues();

        DashboardView view =
                service.build(TENANT, COMPANY, TODAY);

        assertEquals(
                "990,00",
                view.getFormattedVatSales());
    }

    @Test
    void KPI_08_mapsPurchaseVat() {

        configureValues();

        DashboardView view =
                service.build(TENANT, COMPANY, TODAY);

        assertEquals(
                "550,00",
                view.getFormattedVatPurchases());
    }

    @Test
    void KPI_09_mapsCumulativeVatDifference() {

        configureValues();

        DashboardView view =
                service.build(TENANT, COMPANY, TODAY);

        assertEquals(
                "440,00",
                view.getFormattedVatBalance());
    }

    @Test
    void KPI_12_preservesTenantAndRejectsMissingTenant() {

        assertThrows(
                IllegalStateException.class,
                () -> service.build(
                        null, COMPANY, TODAY));

        verifyNoInteractions(
                quoteRepository,
                salesOrderRepository,
                deliveryNoteRepository,
                invoiceRepository,
                purchaseOrderRepository,
                supplierInvoiceRepository,
                itemRepository,
                inventoryMovementRepository,
                incomeStatementWebService,
                vatSettlementWebService,
                paymentDueRepository,
                goodsReceiptRepository
        );

        configureValues();

        service.build(TENANT, COMPANY, TODAY);

        verify(incomeStatementWebService).build(
                eq(TENANT), anyLong(),
                any(LocalDate.class),
                any(LocalDate.class)
        );

        verify(vatSettlementWebService)
                .calculateSettlement(
                        eq(TENANT), anyLong(),
                        any(LocalDate.class),
                        any(LocalDate.class)
                );
    }

    @Test
    void KPI_13_preservesCompanyAndRejectsMissingCompany() {

        assertThrows(
                IllegalStateException.class,
                () -> service.build(
                        TENANT, null, TODAY));

        verifyNoInteractions(
                quoteRepository,
                salesOrderRepository,
                deliveryNoteRepository,
                invoiceRepository,
                purchaseOrderRepository,
                supplierInvoiceRepository,
                itemRepository,
                inventoryMovementRepository,
                incomeStatementWebService,
                vatSettlementWebService,
                paymentDueRepository,
                goodsReceiptRepository
        );

        configureValues();

        service.build(TENANT, COMPANY, TODAY);

        verify(incomeStatementWebService).build(
                anyLong(), eq(COMPANY),
                any(LocalDate.class),
                any(LocalDate.class)
        );

        verify(vatSettlementWebService)
                .calculateSettlement(
                        anyLong(), eq(COMPANY),
                        any(LocalDate.class),
                        any(LocalDate.class)
                );
    }

    @Test
    void KPI_14_emptyDashboardUsesZeroFallback() {

        configure(
                new IncomeStatementView(),
                new VatSettlementView()
        );

        DashboardView view =
                service.build(TENANT, COMPANY, TODAY);

        assertEquals(
                "0,00",
                view.getFormattedPeriodRevenue());

        assertEquals(
                "0,00",
                view.getFormattedPeriodCost());

        assertEquals(
                "0,00",
                view.getFormattedPeriodResult());

        assertEquals(
                "0,00",
                view.getFormattedVatSales());

        assertEquals(
                "0,00",
                view.getFormattedVatPurchases());

        assertEquals(
                "0,00",
                view.getFormattedVatBalance());
    }

    @Test
    void KPI_15_yearChangeStartsNewAccountingYear() {

        configureValues();

        LocalDate december =
                LocalDate.of(2026, 12, 31);

        LocalDate january =
                LocalDate.of(2027, 1, 1);

        service.build(TENANT, COMPANY, december);
        service.build(TENANT, COMPANY, january);

        verifyPeriod(
                LocalDate.of(2026, 1, 1),
                december);

        verifyPeriod(january, january);

        verifyNoMoreInteractions(
                incomeStatementWebService,
                vatSettlementWebService
        );
    }
}
