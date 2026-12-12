package com.gestiva.purchasing.receipt.controller;

import com.gestiva.purchasing.receipt.service.ReceiptPlacementService.Placement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.util.MultiValueMap;

final class ReceiptPlacementParameters {
    private ReceiptPlacementParameters() {}

    static Map<Long, List<Placement>> read(MultiValueMap<String, String> parameters) {
        Map<Long, List<Placement>> result = new LinkedHashMap<>();
        parameters.forEach((name, values) -> {
            if (!name.startsWith("putaway_")) {
                return;
            }
            if (values.size() != 1) {
                throw new IllegalArgumentException("Ripartizione duplicata.");
            }
            String quantity = values.getFirst().trim();
            if (quantity.isEmpty()) {
                return;
            }
            String[] ids = name.substring(8).split("_", -1);
            if (ids.length != 2 || !quantity.matches("[0-9]{1,12}([.,][0-9]{1,3})?")) {
                throw new IllegalArgumentException("Indica quantità valide, con al massimo tre decimali.");
            }
            long lineId = Long.parseLong(ids[0]);
            long locationId = Long.parseLong(ids[1]);
            if (lineId <= 0 || locationId <= 0) {
                throw new IllegalArgumentException("Ubicazione o riga non valida nella ripartizione.");
            }
            result.computeIfAbsent(lineId, ignored -> new ArrayList<>())
                    .add(new Placement(locationId, new BigDecimal(quantity.replace(',', '.'))));
        });
        parameters.forEach((name, values) -> {
            if (!name.startsWith("serialrcv_")) {
                return;
            }
            if (values.size() != 1) {
                throw new IllegalArgumentException("Ubicazione dei seriali duplicata.");
            }
            List<String> serials = values.getFirst().lines()
                    .map(String::strip).filter(value -> !value.isEmpty())
                    .map(value -> value.toUpperCase(Locale.ROOT)).toList();
            if (serials.isEmpty()) {
                return;
            }
            String[] ids = name.substring("serialrcv_".length()).split("_", -1);
            if (ids.length != 2 || serials.stream().anyMatch(value -> value.length() > 150)) {
                throw new IllegalArgumentException("Riga, ubicazione o numero di serie non valido.");
            }
            long lineId = Long.parseLong(ids[0]);
            long locationId = Long.parseLong(ids[1]);
            if (lineId <= 0 || locationId < 0) {
                throw new IllegalArgumentException("Riga o ubicazione dei seriali non valida.");
            }
            result.computeIfAbsent(lineId, ignored -> new ArrayList<>())
                    .add(new Placement(locationId == 0 ? null : locationId, BigDecimal.valueOf(serials.size()), serials));
        });
        return result;
    }
}
