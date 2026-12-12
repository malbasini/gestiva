package com.gestiva.warehouse.item.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ItemForm {

    @NotBlank(message = "Il codice è obbligatorio")
    @Size(max = 60, message = "Il codice non può superare 60 caratteri")
    private String code;

    @NotBlank(message = "Il nome è obbligatorio")
    @Size(max = 180, message = "Il nome non può superare 180 caratteri")
    private String name;

    @Size(max = 500, message = "La descrizione non può superare 500 caratteri")
    private String description;

    @NotBlank(message = "Il tipo articolo è obbligatorio")
    private String itemType;

    @NotBlank(message = "L'unità di misura è obbligatoria")
    @Size(max = 20, message = "L'unità di misura non può superare 20 caratteri")
    private String unitOfMeasure;

    private boolean active = true;

    private boolean trackStock = true;
    private boolean trackLots;
    private String trackingMode;
    private boolean requireLotExpiration;

    @NotBlank(message = "Il prezzo di vendita è obbligatorio")
    private String basePrice;

    private String purchasePrice;

    @NotBlank(message = "L'IVA è obbligatoria")
    private String defaultTaxPct;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getItemType() {
        return itemType;
    }

    public void setItemType(String itemType) {
        this.itemType = itemType;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isTrackStock() {
        return trackStock;
    }

    public void setTrackStock(boolean trackStock) {
        this.trackStock = trackStock;
    }

    public String getTrackingMode() {
        return trackingMode;
    }

    public void setTrackingMode(String trackingMode) {
        this.trackingMode = trackingMode;
    }

    public boolean isTrackLots() {
        return trackLots;
    }

    public void setTrackLots(boolean trackLots) {
        this.trackLots = trackLots;
    }

    public boolean isRequireLotExpiration() {
        return requireLotExpiration;
    }

    public void setRequireLotExpiration(boolean requireLotExpiration) {
        this.requireLotExpiration = requireLotExpiration;
    }

    public String getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(String basePrice) {
        this.basePrice = basePrice;
    }

    public String getPurchasePrice() {
        return purchasePrice;
    }

    public void setPurchasePrice(String purchasePrice) {
        this.purchasePrice = purchasePrice;
    }

    public String getDefaultTaxPct() {
        return defaultTaxPct;
    }

    public void setDefaultTaxPct(String defaultTaxPct) {
        this.defaultTaxPct = defaultTaxPct;
    }
}