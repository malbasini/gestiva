package com.gestiva.warehouse.inventory.movement.controller;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.warehouse.inventory.movement.service.InventoryAdjustmentService;
import com.gestiva.warehouse.inventory.movement.web.InventoryAdjustmentForm;
import com.gestiva.security.tenant.repository.TenantRepository;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.location.service.WarehouseService;
import com.gestiva.warehouse.location.service.WarehouseLocationService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;
import com.gestiva.warehouse.inventory.movement.service.InventorySerialStockService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("/inventory-adjustments")
public class InventoryAdjustmentPageController {

    private final InventoryAdjustmentService inventoryAdjustmentService;
    private final InventorySerialStockService serialStock;
    private final ItemRepository itemRepository;
    private final TenantRepository tenantRepository;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;
    private final WarehouseService warehouseService;
    private final WarehouseLocationService warehouseLocationService;

    public InventoryAdjustmentPageController(
            InventoryAdjustmentService inventoryAdjustmentService,
            ItemRepository itemRepository,
            TenantRepository tenantRepository,
            TenantContext tenantContext,
            CompanyContext companyContext,
            WarehouseService warehouseService,
            WarehouseLocationService warehouseLocationService,
            InventorySerialStockService serialStock) {

        this.inventoryAdjustmentService = inventoryAdjustmentService;
        this.serialStock = serialStock;
        this.itemRepository = itemRepository;
        this.tenantRepository = tenantRepository;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
        this.warehouseService = warehouseService;
        this.warehouseLocationService = warehouseLocationService;
    }

    @GetMapping("/new")
    public String createForm(
            Model model,
            RedirectAttributes redirectAttributes) {
        Long tenantId = tenantContext.getCurrentTenantId();
        Long companyId;
        try {
            companyId = companyContext.requireCurrentCompanyId();
        } catch (IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Seleziona una società prima di effettuare una rettifica di inventario."
            );
            return "redirect:/company/select";
        }
        InventoryAdjustmentForm form = new InventoryAdjustmentForm();
        form.setMovementDate(LocalDate.now());
        form.setAdjustmentType("IN");
        model.addAttribute("inventoryAdjustmentForm", form);
        populateFormOptions(model, tenantId, companyId);
        return "warehouse/inventory/inventory-adjustment-form";
    }

    @GetMapping("/serial-options")
    @ResponseBody
    public List<InventorySerialStockService.SerialOption> serialOptions(
            @RequestParam Long itemId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long tenantId = tenantContext.getCurrentTenantId();
        companyContext.requireCurrentCompanyId();
        if (!canAdjustLots(tenantId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Le rettifiche con seriali sono riservate al piano Professional attivo.");
        }
        return serialStock.available(tenantId, companyContext.requireCurrentCompanyId(), itemId, date);
    }

    @PostMapping
    public String create(
            @Valid InventoryAdjustmentForm inventoryAdjustmentForm,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        Long tenantId = tenantContext.getCurrentTenantId();
        Long companyId;
        try {
            companyId = companyContext.requireCurrentCompanyId();
        } catch (IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Seleziona una società prima di registrare una rettifica di inventario."
            );
            return "redirect:/company/select";
        }
        if (bindingResult.hasErrors()) {
            populateFormOptions(model, tenantId, companyId);
            return "warehouse/inventory/inventory-adjustment-form";
        }
        try {
            if (inventoryAdjustmentForm.getLotId() != null && !canAdjustLots(tenantId)) {
                throw new BusinessException("Le rettifiche con lotto sono riservate al piano Professional attivo.");
            }
            if (!inventoryAdjustmentForm.getSerialIds().isEmpty() && !canAdjustLots(tenantId)) {
                throw new BusinessException("Le rettifiche con seriali sono riservate al piano Professional attivo.");
            }
            Long movementId = inventoryAdjustmentService.registerAdjustment(
                    tenantId,
                    inventoryAdjustmentForm
            );
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    inventoryAdjustmentForm.getSerialIds().isEmpty()
                            ? "Rettifica di magazzino registrata correttamente. Movimento n. " + movementId
                            : "Carico registrato per " + inventoryAdjustmentForm.getSerialIds().size() + " numeri di serie."
            );
            return "redirect:/items";

        } catch (BusinessException ex) {
            populateFormOptions(model, tenantId, companyId);
            model.addAttribute("errorMessage", ex.getMessage());
            return "warehouse/inventory/inventory-adjustment-form";
        }
    }
    private void populateFormOptions(
            Model model,
            Long tenantId,
            Long companyId) {

        model.addAttribute(
                "itemOptions",
                itemRepository.findByTenantIdAndActiveTrueOrderByCodeAsc(tenantId).stream()
                        .filter(Item::isTrackStock)
                        .map(item -> new ItemOption(item.getId(), item.getCode() + " - " + item.getName(),
                                item.getTrackingType() == InventoryTrackingType.LOT,
                                item.getTrackingType() == InventoryTrackingType.SERIAL))
                        .toList()
        );
        model.addAttribute("canAdjustLots", canAdjustLots(tenantId));
        // Magazzini attivi autorizzati per la società corrente.
        var warehouses = warehouseService.findActive(
                tenantId, companyId
        );

        model.addAttribute("warehouseOptions", warehouses);

        // Solo ubicazioni attive dei magazzini autorizzati.
        var locationOptions = warehouses.stream()
                .flatMap(warehouse ->
                        warehouseLocationService.findAll(
                                tenantId,
                                companyId,
                                warehouse.getId()
                        ).stream()
                        .filter(location -> location.isActive())
                        .map(location -> new LocationOption(
                                location.getId(),
                                warehouse.getId(),
                                location.getCode(),
                                location.getName()
                        ))
                )
                .toList();

        model.addAttribute("locationOptions", locationOptions);
        model.addAttribute("activeMenu", "items");
    }

    private boolean canAdjustLots(Long tenantId) {
        return tenantId != null && tenantRepository.findById(tenantId)
                .map(tenant -> tenant.isSubscriptionActive()
                        && "PROFESSIONAL".equalsIgnoreCase(tenant.getSubscriptionPlan()))
                .orElse(false);
    }

    public record ItemOption(Long id, String label, boolean trackedByLot, boolean trackedBySerial) {
    }

    public record LocationOption(
            Long id,
            Long warehouseId,
            String code,
            String name) {
    }
}