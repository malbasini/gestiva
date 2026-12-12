package com.gestiva.warehouse.item.web;

import com.gestiva.warehouse.item.entity.InventoryTrackingType;

public class ItemDetailView {

    private Long id;
    private String code;
    private String name;
    private String description;
    private String itemType;
    private String unitOfMeasure;
    private boolean active;
    private boolean trackStock;
    private String formattedBasePrice;
    private String formattedPurchasePrice;
    private String formattedDefaultTaxPct;
    private String formattedStockBalance;
    private boolean stockManaged;
    private InventoryTrackingType trackingType;

    public void setTrackingType(InventoryTrackingType trackingType) {
        this.trackingType = trackingType;
    }

    public boolean isSerialTracked() {
        return stockManaged && trackingType == InventoryTrackingType.SERIAL;
    }

    public String getTrackingLabel() {
        if (!stockManaged || trackingType == null) {
            return "—";
        }
        return switch (trackingType) {
            case NONE -> "Nessuna";
            case LOT -> "Lotti";
            case SERIAL -> "Seriali";
        };
    }

    public String getFormattedStockBalance() {
        return formattedStockBalance;
    }

    public void setFormattedStockBalance(String formattedStockBalance) {
        this.formattedStockBalance = formattedStockBalance;
    }

    public boolean isStockManaged() {
        return stockManaged;
    }

    public void setStockManaged(boolean stockManaged) {
        this.stockManaged = stockManaged;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }    public String getItemType() {
        return itemType;
    }

    public void setItemType(String itemType) {
        this.itemType = itemType;
    }    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }    public boolean isTrackStock() {
        return trackStock;
    }

    public void setTrackStock(boolean trackStock) {
        this.trackStock = trackStock;
    }    public String getFormattedBasePrice() {
        return formattedBasePrice;
    }

    public void setFormattedBasePrice(String formattedBasePrice) {
        this.formattedBasePrice = formattedBasePrice;
    }

    public String getFormattedPurchasePrice() {
        return formattedPurchasePrice;
    }

    public void setFormattedPurchasePrice(String formattedPurchasePrice) {
        this.formattedPurchasePrice = formattedPurchasePrice;
    }    public String getFormattedDefaultTaxPct() {
        return formattedDefaultTaxPct;
    }

    public void setFormattedDefaultTaxPct(String formattedDefaultTaxPct) {
        this.formattedDefaultTaxPct = formattedDefaultTaxPct;
    }
}