package com.gestiva.logistics.ddt.controller;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.logistics.ddt.service.DeliveryNoteService;
import com.gestiva.security.usercontext.TenantContext;
import com.gestiva.warehouse.inventory.movement.web.DocumentLotSelection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.util.MultiValueMap;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/orders")
public class DeliveryNoteCreationPageController {

    private final DeliveryNoteService deliveryNoteService;
    private final TenantContext tenantContext;

    public DeliveryNoteCreationPageController(
            DeliveryNoteService deliveryNoteService,
            TenantContext tenantContext) {

        this.deliveryNoteService = deliveryNoteService;
        this.tenantContext = tenantContext;
    }

    private Set<Long> fefoOrderLines(MultiValueMap<String, String> parameters) {
        Set<Long> lines = new LinkedHashSet<>();
        parameters.forEach((name, values) -> {
            if (!name.startsWith("fefo_")) {
                return;
            }
            try {
                long lineId = Long.parseLong(name.substring(5));
                if (lineId <= 0 || !values.equals(java.util.List.of("true")) || !lines.add(lineId)) {
                    throw new BusinessException("Selezione FEFO non valida.");
                }
            } catch (NumberFormatException ex) {
                throw new BusinessException("Selezione FEFO non valida.");
            }
        });
        return lines;
    }

    private Map<Long, List<Long>> serialsByOrderLine(MultiValueMap<String, String> parameters) {
        Map<Long, List<Long>> result = new LinkedHashMap<>();
        Set<Long> selected = new LinkedHashSet<>();
        parameters.forEach((name, values) -> {
            if (!name.startsWith("serial_")) {
                return;
            }
            try {
                long lineId = Long.parseLong(name.substring(7));
                var serialIds = values.stream().map(Long::valueOf).toList();
                if (lineId <= 0 || serialIds.isEmpty() || result.putIfAbsent(lineId, serialIds) != null) {
                    throw new BusinessException("Selezione numeri di serie non valida.");
                }
                for (long serialId : serialIds) {
                    if (serialId <= 0 || !selected.add(serialId)) {
                        throw new BusinessException("Ogni numero di serie può essere selezionato una sola volta.");
                    }
                }
            } catch (NumberFormatException ex) {
                throw new BusinessException("Selezione numeri di serie non valida.");
            }
        });
        return result;
    }

    @PostMapping("/{id}/delivery-note")
    public String createDeliveryNote(
            @PathVariable Long id,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long locationId,
            @RequestParam MultiValueMap<String, String> parameters,
            RedirectAttributes redirectAttributes) {

        Long resolvedTenantId = tenantContext.getCurrentTenantId();

        try {
            if (warehouseId == null) {
                throw new BusinessException(
                        "Selezionare un magazzino di partenza."
                );
            }
            // Gestiva V2 - Creazione DDT nella società attiva.
            // Il servizio valida magazzino, ubicazione e ordine.
            deliveryNoteService.createFromSalesOrder(
                    resolvedTenantId,
                    id,
                    warehouseId,
                    locationId,
                    DocumentLotSelection.fromParameters(parameters),
                    fefoOrderLines(parameters),
                    serialsByOrderLine(parameters)
            );
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "DDT creato correttamente."
            );
            return "redirect:/orders/" + id
                    + "?tenantId=" + resolvedTenantId;

        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    ex.getMessage()
            );
            return "redirect:/orders/" + id
                    + "?tenantId=" + resolvedTenantId;
        }
    }
}