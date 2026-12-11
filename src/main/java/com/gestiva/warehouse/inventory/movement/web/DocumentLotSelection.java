package com.gestiva.warehouse.inventory.movement.web;

import com.gestiva.common.exception.BusinessException;
import org.springframework.util.MultiValueMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DocumentLotSelection {
    private DocumentLotSelection() {
    }

    public static Map<Long, Long> fromParameters(MultiValueMap<String, String> parameters) {
        Map<Long, Long> lots = new LinkedHashMap<>();
        parameters.forEach((name, values) -> {
            if (!name.startsWith("lot_")) {
                return;
            }
            if (values.size() != 1) {
                throw new BusinessException("Selezione lotto duplicata.");
            }
            try {
                long orderLineId = Long.parseLong(name.substring(4));
                long lotId = Long.parseLong(values.get(0));
                if (orderLineId <= 0 || lotId <= 0 || lots.putIfAbsent(orderLineId, lotId) != null) {
                    throw new BusinessException("Selezione lotto non valida.");
                }
            } catch (NumberFormatException ex) {
                throw new BusinessException("Seleziona un lotto valido per ogni riga tracciata.");
            }
        });
        return lots;
    }
}
