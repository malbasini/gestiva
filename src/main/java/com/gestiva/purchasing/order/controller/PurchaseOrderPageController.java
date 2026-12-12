package com.gestiva.purchasing.order.controller;

import com.gestiva.purchasing.order.repository.PurchaseOrderLineRepository;
import com.gestiva.purchasing.order.web.PurchaseOrderForm;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.service.ItemLocationAssignmentService;
import java.math.BigDecimal;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.tracking.service.InventoryLotService;
import com.gestiva.purchasing.order.web.PurchaseOrderWebService;
import com.gestiva.purchasing.supplier.web.SupplierWebService;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.warehouse.location.service.WarehouseService;
import com.gestiva.warehouse.location.service.WarehouseLocationService;
import java.util.ArrayList;
import java.util.List;
import com.gestiva.warehouse.item.web.ItemWebService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/purchase-orders")
public class PurchaseOrderPageController {

    private final PurchaseOrderWebService purchaseOrderWebService;
    private final SupplierWebService supplierWebService;
    private final ItemWebService itemWebService;
    private final TenantContext tenantContext;
    private final WarehouseService warehouseService;
    private final WarehouseLocationService warehouseLocationService;
    private final CompanyContext companyContext;
    private final PurchaseOrderLineRepository orderLineRepository;
    private final ItemRepository itemRepository;
    private final InventoryLotService lotService;
    private final ItemLocationAssignmentService assignments;

    public PurchaseOrderPageController(PurchaseOrderWebService purchaseOrderWebService,
                                       SupplierWebService supplierWebService,
                                       ItemWebService itemWebService,
                                       TenantContext tenantContext,
                                       WarehouseService warehouseService,
                                       WarehouseLocationService warehouseLocationService,
                                       CompanyContext companyContext,
                                       PurchaseOrderLineRepository orderLineRepository,
                                       ItemRepository itemRepository,
                                       InventoryLotService lotService, ItemLocationAssignmentService assignments) {
        this.purchaseOrderWebService = purchaseOrderWebService;
        this.supplierWebService = supplierWebService;
        this.itemWebService = itemWebService;
        this.tenantContext = tenantContext;
        this.warehouseService = warehouseService;
        this.warehouseLocationService = warehouseLocationService;
        this.companyContext = companyContext;
        this.orderLineRepository = orderLineRepository;
        this.itemRepository = itemRepository;
        this.lotService = lotService;
        this.assignments = assignments;
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();
        var order = purchaseOrderWebService.getDetail(tenantId, id);
        model.addAttribute("purchaseOrder", order);
        Long companyId = companyContext.requireCurrentCompanyId();
        if (order.isCanReceiveGoods() || order.isCanReceivePartialGoods()) {
            var receiptRows = receiptRows(tenantId, companyId, id);
            var lotRows = receiptRows.stream().filter(ReceiptRow::trackedByLot).toList();
            var serialRows = receiptRows.stream().filter(ReceiptRow::trackedBySerial).toList();
            model.addAttribute("receiptSerialRows", serialRows);
            model.addAttribute("receiptPlacementRows", receiptRows.stream()
                    .filter(row -> !row.trackedBySerial() && !row.locations().isEmpty()).toList());
            if (order.isCanReceivePartialGoods()) {
                var remainingLines = order.getLines().stream()
                        .filter(line -> line.getRemainingBaseQuantity() != null
                                && line.getRemainingBaseQuantity().signum() > 0)
                        .map(line -> line.getLineId()).collect(java.util.stream.Collectors.toSet());
                model.addAttribute("partialPlacementRows", receiptRows.stream()
                        .filter(row -> !row.trackedBySerial() && !row.locations().isEmpty()
                                && remainingLines.contains(row.lineId())).toList());
                model.addAttribute("partialSerialRows", serialRows.stream()
                        .filter(row -> remainingLines.contains(row.lineId())).toList());
            }
            model.addAttribute("receiptLotRows", lotRows);
            if (!lotRows.isEmpty()) {
                order.setCanReceivePartialGoods(false);
            }
        }

        // Gestiva V2 - Magazzini attivi della società corrente.
        var warehouses = warehouseService.findActive(
                tenantId, companyId
        );

        model.addAttribute("warehouseOptions", warehouses);

        List<LocationOption> locationOptions = new ArrayList<>();

        for (var warehouse : warehouses) {
            for (var location : warehouseLocationService.findAll(
                    tenantId, companyId, warehouse.getId())) {

                if (location.isActive()) {
                    locationOptions.add(new LocationOption(
                            location.getId(),
                            warehouse.getId(),
                            location.getCode(),
                            location.getName()
                    ));
                }
            }
        }

        model.addAttribute(
                "locationOptions",
                List.copyOf(locationOptions)
        );

        model.addAttribute("activeMenu", "purchaseOrders");
        return "purchasing/order/purchase-order-detail";
    }

    private List<ReceiptRow> receiptRows(Long tenantId, Long companyId, Long orderId) {
        List<ReceiptRow> result = new ArrayList<>();
        for (var line : orderLineRepository.findByTenantIdAndPurchaseOrderIdOrderByLineNoAsc(tenantId, orderId)) {
            if (line.getItemId() == null) {
                continue;
            }

            var item = itemRepository.findByTenantIdAndId(tenantId, line.getItemId()).orElse(null);
            if (item == null || !item.isTrackStock()) {
                continue;
            }

            boolean trackedByLot = item.getTrackingType() == InventoryTrackingType.LOT;
            var choices = trackedByLot ? lotService.findActive(tenantId, companyId, item.getId()).stream()
                    .map(lot -> new LotOption(lot.getId(), lot.getLotCode())).toList() : List.<LotOption>of();
            var validQuantity = line.getQuantity() != null && line.getConversionFactor() != null;
            var locations = validQuantity ? assignments.choices(tenantId, companyId, item.getId())
                    .stream().filter(location -> location.assigned() && location.selectable()).toList()
                    : List.<ItemLocationAssignmentService.LocationChoice>of();
            BigDecimal baseQuantity = validQuantity ? line.getQuantity().multiply(line.getConversionFactor()) : null;
            result.add(new ReceiptRow(line.getId(), line.getLineNo(), item.getId(), item.getCode(),
                    trackedByLot, item.getTrackingType() == InventoryTrackingType.SERIAL, choices, locations, baseQuantity));
        }
        return result;
    }

    public record ReceiptRow(Long lineId, int lineNo, Long itemId, String itemCode,
                             boolean trackedByLot, boolean trackedBySerial, List<LotOption> choices,
                             List<ItemLocationAssignmentService.LocationChoice> locations, BigDecimal baseQuantity) {}
    public record LotOption(Long id, String code) {}

    @GetMapping("/new")
    public String createForm(Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();
        model.addAttribute("purchaseOrderForm", purchaseOrderWebService.buildCreateForm());
        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("formMode", "create");
        model.addAttribute("activeMenu", "purchaseOrders");
        return "purchasing/order/purchase-order-form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        Long tenantId = tenantContext.getCurrentTenantId();
        try {
            if (bindingResult.hasErrors()) {
                model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
                model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
                model.addAttribute("formMode", "create");
                model.addAttribute("activeMenu", "purchaseOrders");
                model.addAttribute("errorMessage", bindingResult.getAllErrors().getFirst().getDefaultMessage());
                return "purchasing/order/purchase-order-form";
            }
            purchaseOrderWebService.validateLines(form.getLines());
            Long id = purchaseOrderWebService.create(tenantId, form);
            redirectAttributes.addFlashAttribute("successMessage", "Ordine fornitore creato con successo.");
            return "redirect:/purchase-orders/" + id;
        }
        catch(Exception ex)
        {
            model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
            model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
            model.addAttribute("formMode", "create");
            model.addAttribute("activeMenu", "purchaseOrders");
            model.addAttribute("errorMessage", ex.getMessage());
            return "purchasing/order/purchase-order-form";
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();
        model.addAttribute("purchaseOrderForm", purchaseOrderWebService.getForm(tenantId, id));
        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("purchaseOrderId", id);
        model.addAttribute("formMode", "edit");
        model.addAttribute("activeMenu", "purchaseOrders");
        return "purchasing/order/purchase-order-form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @Valid @ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        Long tenantId = tenantContext.getCurrentTenantId();
        if (bindingResult.hasErrors()) {
            model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
            model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
            model.addAttribute("purchaseOrderId", id);
            model.addAttribute("formMode", "edit");
            model.addAttribute("activeMenu", "purchaseOrders");
            model.addAttribute("errorMessage", bindingResult.getAllErrors().getFirst().getDefaultMessage());
            return "purchasing/order/purchase-order-form";
        }

        try {
            purchaseOrderWebService.validateLines(form.getLines());
            purchaseOrderWebService.update(tenantId, id, form);
            redirectAttributes.addFlashAttribute("successMessage", "Ordine fornitore aggiornato con successo.");
        }
        catch(Exception ex)
        {
            model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
            model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
            model.addAttribute("purchaseOrderId", id);
            model.addAttribute("formMode", "edit");
            model.addAttribute("activeMenu", "purchaseOrders");
            model.addAttribute("errorMessage", ex.getMessage());
            return "purchasing/order/purchase-order-form";
        }
        return "redirect:/purchase-orders/" + id;
    }
    @PostMapping(params = "recalculate")
    public String recalculateCreate(
            @ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
            Model model
    ) {
        Long tenantId = tenantContext.getCurrentTenantId();

        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("formMode", "create");
        model.addAttribute("activeMenu", "purchaseOrders");

        try {
            model.addAttribute(
                    "totalsPreview",
                    purchaseOrderWebService.calculatePreviewTotals(form)
            );
        } catch (Exception ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }

        return "purchasing/order/purchase-order-form";
    }

    @PostMapping(value = "/{id}", params = "recalculate")
    public String recalculateEdit(
            @PathVariable Long id,
            @ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
            Model model
    ) {
        Long tenantId = tenantContext.getCurrentTenantId();

        // Verifica che l'ordine appartenga al contesto corrente.
        purchaseOrderWebService.getForm(tenantId, id);

        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("purchaseOrderId", id);
        model.addAttribute("formMode", "edit");
        model.addAttribute("activeMenu", "purchaseOrders");

        try {
            model.addAttribute(
                    "totalsPreview",
                    purchaseOrderWebService.calculatePreviewTotals(form)
            );
        } catch (Exception ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }

        return "purchasing/order/purchase-order-form";
    }

    @PostMapping(params = "addLine")
    public String addLineCreate(@ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
                                Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();

        form.getLines().add(purchaseOrderWebService.buildDefaultLine());

        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("formMode", "create");
        model.addAttribute("activeMenu", "purchaseOrders");
        return "purchasing/order/purchase-order-form";
    }
    @PostMapping(params = "removeLine")
    public String removeLineCreate(@ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
                                   @RequestParam("removeLine") int index,
                                   Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();

        if (form.getLines() != null && index >= 0 && index < form.getLines().size()) {
            form.getLines().remove(index);
        }

        if (form.getLines() == null || form.getLines().isEmpty()) {
            form.getLines().add(purchaseOrderWebService.buildDefaultLine());
        }

        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("formMode", "create");
        model.addAttribute("activeMenu", "purchaseOrders");
        return "purchasing/order/purchase-order-form";
    }

    @PostMapping(value = "/{id}", params = "addLine")
    public String addLineEdit(@PathVariable Long id,
                              @ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
                              Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();

        form.getLines().add(purchaseOrderWebService.buildDefaultLine());

        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("purchaseOrderId", id);
        model.addAttribute("formMode", "edit");
        model.addAttribute("activeMenu", "purchaseOrders");
        return "purchasing/order/purchase-order-form";
    }

    @PostMapping(value = "/{id}", params = "removeLine")
    public String removeLineEdit(@PathVariable Long id,
                                 @ModelAttribute("purchaseOrderForm") PurchaseOrderForm form,
                                 @RequestParam("removeLine") int index,
                                 Model model) {
        Long tenantId = tenantContext.getCurrentTenantId();

        if (form.getLines() != null && index >= 0 && index < form.getLines().size()) {
            form.getLines().remove(index);
        }

        if (form.getLines() == null || form.getLines().isEmpty()) {
            form.getLines().add(purchaseOrderWebService.buildDefaultLine());
        }

        model.addAttribute("supplierOptions", supplierWebService.findOptions(tenantId));
        model.addAttribute("itemOptions", itemWebService.findOptions(tenantId));
        model.addAttribute("purchaseOrderId", id);
        model.addAttribute("formMode", "edit");
        model.addAttribute("activeMenu", "purchaseOrders");
        return "purchasing/order/purchase-order-form";
    }

    @GetMapping
    public String list(@RequestParam(name = "page", defaultValue = "0") int page,
                       @RequestParam(name = "size", defaultValue = "10") int size,
                       @RequestParam(name = "q", required = false) String q,
                       @RequestParam(name = "status", required = false) String status,
                       @RequestParam(name = "dateFrom", required = false)
                       @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate dateFrom,
                       @RequestParam(name = "dateTo", required = false)
                       @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
                       java.time.LocalDate dateTo,
                       Model model) {

        Long tenantId = tenantContext.getCurrentTenantId();

        var resultPage = purchaseOrderWebService.findPage(tenantId, page, size, q, status, dateFrom, dateTo);
        model.addAttribute("page", resultPage);
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("dateFrom", dateFrom);
        model.addAttribute("dateTo", dateTo);
        model.addAttribute("size", size);
        model.addAttribute("activeMenu", "purchaseOrders");

        return "purchasing/order/purchase-order-list";
    }









    public record LocationOption(
            Long id,
            Long warehouseId,
            String code,
            String name) {
    }

}