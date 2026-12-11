package com.gestiva.sales.order.controller;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.sales.order.web.SalesOrderDetailWebService;
import com.gestiva.sales.order.repository.SalesOrderLineRepository;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.tracking.service.DeliveryLotFefoService;
import com.gestiva.warehouse.tracking.service.InventoryLotService;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.warehouse.location.repository.WarehouseRepository;
import com.gestiva.warehouse.location.repository.WarehouseLocationRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/orders")
public class SalesOrderDetailPageController {

    private final SalesOrderDetailWebService salesOrderDetailWebService;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;
    private final WarehouseRepository warehouseRepository;
    private final WarehouseLocationRepository warehouseLocationRepository;
    private final SalesOrderLineRepository orderLineRepository;
    private final ItemRepository itemRepository;
    private final InventoryLotService lotService;
    private final DeliveryLotFefoService deliveryLotFefoService;

    public record LocationOption(
            Long id,
            Long warehouseId,
            String code,
            String name
    ) {}

    public SalesOrderDetailPageController(
            SalesOrderDetailWebService salesOrderDetailWebService,
            TenantContext tenantContext,
            CompanyContext companyContext,
            WarehouseRepository warehouseRepository,
            WarehouseLocationRepository warehouseLocationRepository,
            SalesOrderLineRepository orderLineRepository,
            ItemRepository itemRepository,
            InventoryLotService lotService,
            DeliveryLotFefoService deliveryLotFefoService) {

        this.salesOrderDetailWebService = salesOrderDetailWebService;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
        this.warehouseRepository = warehouseRepository;
        this.warehouseLocationRepository = warehouseLocationRepository;
        this.orderLineRepository = orderLineRepository;
        this.itemRepository = itemRepository;
        this.lotService = lotService;
        this.deliveryLotFefoService = deliveryLotFefoService;
    }
    @GetMapping("/{id}")
    public String detail(
            @PathVariable Long id,
            @RequestParam(required = false) Long tenantId,
            Model model) {
        Long resolvedTenantId = tenantContext.getCurrentTenantId();
        // Il servizio verifica già che l'ordine appartenga
        // alla società attiva.
        var order = salesOrderDetailWebService.getDetail(
                resolvedTenantId,
                id
        );
        model.addAttribute("order", order);
        model.addAttribute("tenantId", resolvedTenantId);
        model.addAttribute("activeMenu", "orders");
        // Carichiamo i magazzini soltanto quando
        // è possibile generare un DDT.
        if (order.isDeliveryNoteCreatable()) {
            Long companyId = companyContext.resolveCurrentCompanyId();
            if (companyId == null) {
                throw new BusinessException(
                        "Nessuna società attiva selezionata."
                );
            }
            var warehouses = warehouseRepository
                    .findByTenantIdAndCompanyIdAndActiveTrueOrderByCodeAsc(
                            resolvedTenantId,
                            companyId
                    );
            model.addAttribute("warehouses", warehouses);
            model.addAttribute("deliveryLotRows", deliveryLotRows(resolvedTenantId, companyId, id));

            List<LocationOption> locationOptions = new ArrayList<>();

            for (var warehouse : warehouses) {
                var locations = warehouseLocationRepository
                        .findByTenantIdAndWarehouseIdAndActiveTrueOrderByCodeAsc(
                                resolvedTenantId,
                                warehouse.getId()
                        );

                for (var location : locations) {
                    locationOptions.add(new LocationOption(
                            location.getId(),
                            warehouse.getId(),
                            location.getCode(),
                            location.getName()
                    ));
                }
            }

            model.addAttribute(
                    "locationOptions",
                    List.copyOf(locationOptions)
            );
        }
        return "order/order-detail";
    }

    @GetMapping("/{id}/delivery-note/lines/{lineId}/fefo")
    @ResponseBody
    public DeliveryLotFefoService.Suggestion suggestDeliveryLot(
            @PathVariable Long id,
            @PathVariable Long lineId,
            @RequestParam Long warehouseId,
            @RequestParam(required = false) Long locationId) {
        Long tenantId = tenantContext.getCurrentTenantId();
        Long companyId = companyContext.resolveCurrentCompanyId();
        if (companyId == null || !salesOrderDetailWebService.getDetail(tenantId, id).isDeliveryNoteCreatable()) {
            throw new BusinessException("Il DDT non è disponibile per questo ordine.");
        }

        var line = orderLineRepository.findByTenantIdAndCompanyIdAndSalesOrderIdOrderByLineNoAsc(
                        tenantId, companyId, id).stream()
                .filter(row -> lineId.equals(row.getId()) && row.getItemId() != null)
                .findFirst()
                .orElseThrow(() -> new BusinessException("Riga ordine non disponibile."));
        var item = itemRepository.findByTenantIdAndId(tenantId, line.getItemId())
                .orElseThrow(() -> new BusinessException("Articolo non disponibile."));
        if (!item.isTrackStock() || item.getTrackingType() != InventoryTrackingType.LOT) {
            throw new BusinessException("La riga non è gestita a lotti.");
        }

        var factor = line.getConversionFactor() != null ? line.getConversionFactor() : BigDecimal.ONE;
        var baseQuantity = line.getQuantity().multiply(factor);
        if (factor.signum() <= 0 || baseQuantity.signum() <= 0 || baseQuantity.stripTrailingZeros().scale() > 3
                || baseQuantity.precision() - baseQuantity.scale() > 12) {
            throw new BusinessException("Quantità base non valida per la riga ordine.");
        }
        return deliveryLotFefoService.suggest(
                tenantId, companyId, warehouseId, locationId, item.getId(), baseQuantity, LocalDate.now());
    }

    private List<DeliveryLotRow> deliveryLotRows(Long tenantId, Long companyId, Long orderId) {
        List<DeliveryLotRow> result = new ArrayList<>();
        for (var line : orderLineRepository.findByTenantIdAndCompanyIdAndSalesOrderIdOrderByLineNoAsc(
                tenantId, companyId, orderId)) {
            if (line.getItemId() == null) {
                continue;
            }

            var item = itemRepository.findByTenantIdAndId(tenantId, line.getItemId()).orElse(null);
            if (item != null && item.isTrackStock() && item.getTrackingType() == InventoryTrackingType.LOT) {
                var choices = lotService.findActive(tenantId, item.getId()).stream()
                        .map(lot -> new LotOption(lot.getId(), lot.getLotCode()))
                        .toList();
                result.add(new DeliveryLotRow(line.getId(), line.getLineNo(), item.getCode(), choices));
            }
        }
        return result;
    }

    public record DeliveryLotRow(Long lineId, int lineNo, String itemCode, List<LotOption> choices) {}
    public record LotOption(Long id, String code) {}
}