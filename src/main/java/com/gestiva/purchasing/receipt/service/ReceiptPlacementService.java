package com.gestiva.purchasing.receipt.service;

import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ReceiptPlacementService {
    private final JdbcTemplate jdbc;

    public ReceiptPlacementService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public static List<CostedPlacement> cost(List<Placement> placements, BigDecimal quantity, BigDecimal totalCost,
                                             BigDecimal unitCost) {
        BigDecimal placed = BigDecimal.ZERO;
        var locations = new java.util.HashSet<Long>();
        for (Placement placement : placements) {
            var part = placement.quantity();
            if (placement.locationId() == null || placement.locationId() <= 0
                    || !locations.add(placement.locationId()) || part == null || part.signum() <= 0
                    || part.stripTrailingZeros().scale() > 3 || part.precision() - part.scale() > 12) {
                throw new BusinessException("Quantità o ubicazione non valida nella ripartizione.");
            }
            placed = placed.add(part);
        }
        if (placed.compareTo(quantity) != 0) {
            throw new BusinessException("La quantità ripartita deve coincidere con il totale della riga in unità base.");
        }

        // Calcola le quote ai costi FIFO esistenti e assorbe lo scarto di arrotondamento
        // su una delle ubicazioni, quando la precisione del costo unitario lo consente.
        var costs = new ArrayList<CostedPlacement>();
        BigDecimal sum = BigDecimal.ZERO;
        int zeroCosts = 0;
        for (Placement placement : placements) {
            BigDecimal cost = placement.quantity().multiply(unitCost).setScale(4, RoundingMode.HALF_UP);
            if (cost.signum() == 0) {
                zeroCosts++;
            }
            costs.add(new CostedPlacement(placement.locationId(), placement.quantity(), unitCost, cost));
            sum = sum.add(cost);
        }
        BigDecimal difference = totalCost.subtract(sum);
        if (difference.signum() == 0 && zeroCosts == 0) {
            return List.copyOf(costs);
        }
        for (int i = 0; i < costs.size(); i++) {
            var current = costs.get(i);
            if (zeroCosts > (current.totalCost().signum() == 0 ? 1 : 0)) {
                continue;
            }
            BigDecimal corrected = current.totalCost().add(difference);
            try {
                BigDecimal correctedUnit = GoodsReceiptFifoCostReconciler.reconcile(current.quantity(), corrected);
                costs.set(i, new CostedPlacement(current.locationId(), current.quantity(), correctedUnit, corrected));
                return List.copyOf(costs);
            } catch (BusinessException ex) {
                // Prova un'altra quantità per rappresentare esattamente il costo.
            }
        }
        throw new BusinessException("Il costo FIFO della ripartizione non è riconciliabile a quattro decimali.");
    }

    public void record(Long receiptLineId, Long locationId, Long movementId) {
        jdbc.update("""
                INSERT INTO goods_receipt_line_placement (goods_receipt_line_id, location_id, movement_id)
                VALUES (?, ?, ?)
                """, receiptLineId, locationId, movementId);
    }

    public java.util.Map<Integer, List<RecordedPlacement>> find(Long tenantId, Long companyId, Long receiptId) {
        var result = new java.util.LinkedHashMap<Integer, List<RecordedPlacement>>();
        jdbc.query("""
                SELECT line.line_no, loc.code, loc.name, m.quantity
                FROM goods_receipt_line_placement p
                JOIN goods_receipt_line line ON line.id = p.goods_receipt_line_id
                JOIN goods_receipt receipt ON receipt.id = line.goods_receipt_id AND receipt.tenant_id = line.tenant_id
                JOIN inventory_movement m ON m.id = p.movement_id AND m.tenant_id = receipt.tenant_id
                   AND m.company_id = receipt.company_id
                JOIN warehouse_location loc ON loc.id = p.location_id AND loc.id = m.location_id
                   AND loc.tenant_id = m.tenant_id AND loc.warehouse_id = m.warehouse_id
                WHERE receipt.tenant_id = ? AND receipt.company_id = ? AND receipt.id = ?
                ORDER BY line.line_no, loc.code
                """, row -> {
                    int lineNo = row.getInt("line_no");
                    result.computeIfAbsent(lineNo, ignored -> new ArrayList<>())
                            .add(new RecordedPlacement(row.getString("code"), row.getString("name"),
                                    row.getBigDecimal("quantity")));
                }, tenantId, companyId, receiptId);
        return result;
    }

    public record Placement(Long locationId, BigDecimal quantity) {}
    public record CostedPlacement(Long locationId, BigDecimal quantity, BigDecimal unitCost, BigDecimal totalCost) {}
    public record RecordedPlacement(String code, String name, BigDecimal quantity) {}
}
