package com.gestiva.warehouse.item.web;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.common.exception.NotFoundException;
import com.gestiva.warehouse.item.entity.ItemType;
import com.gestiva.common.util.NumberInputUtils;
import com.gestiva.documents.pdf.PdfFormatUtils;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.security.tenant.repository.TenantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.item.repository.ItemUomRepository;
import com.gestiva.purchasing.order.repository.PurchaseOrderLineRepository;
import com.gestiva.purchasing.receipt.repository.GoodsReceiptLineRepository;
import com.gestiva.purchasing.invoice.repository.SupplierInvoiceLineRepository;
import com.gestiva.sales.order.repository.SalesOrderLineRepository;
import com.gestiva.sales.quote.repository.QuoteLineRepository;
import com.gestiva.warehouse.inventory.movement.repository.InventoryMovementRepository;
import com.gestiva.warehouse.inventory.movement.web.InventoryLedgerWebService;
import jakarta.persistence.Convert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.gestiva.warehouse.uom.entity.UnitOfMeasure;
import com.gestiva.warehouse.uom.repository.UnitOfMeasureRepository;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;
import com.gestiva.warehouse.tracking.repository.InventorySerialRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class ItemWebService {

    private final ItemRepository itemRepository;

    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private InventoryLotRepository inventoryLotRepository;
    @Autowired
    private InventorySerialRepository inventorySerialRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryLedgerWebService inventoryLedgerWebService;
    private final UnitOfMeasureRepository unitOfMeasureRepository;
    private final ItemUomRepository itemUomRepository;
    private final PurchaseOrderLineRepository purchaseOrderLineRepository;
    private final GoodsReceiptLineRepository goodsReceiptLineRepository;
    private final SupplierInvoiceLineRepository supplierInvoiceLineRepository;
    private final SalesOrderLineRepository salesOrderLineRepository;
    private final QuoteLineRepository quoteLineRepository;



    public ItemWebService(
            ItemRepository itemRepository,
            InventoryMovementRepository inventoryMovementRepository,
            InventoryLedgerWebService inventoryLedgerWebService,
            UnitOfMeasureRepository unitOfMeasureRepository,
            ItemUomRepository itemUomRepository,
            PurchaseOrderLineRepository purchaseOrderLineRepository,
            GoodsReceiptLineRepository goodsReceiptLineRepository,
            SupplierInvoiceLineRepository supplierInvoiceLineRepository,
            SalesOrderLineRepository salesOrderLineRepository,
            QuoteLineRepository quoteLineRepository) {

        this.itemRepository = itemRepository;
        this.inventoryMovementRepository = inventoryMovementRepository;
        this.inventoryLedgerWebService = inventoryLedgerWebService;
        this.unitOfMeasureRepository = unitOfMeasureRepository;
        this.itemUomRepository = itemUomRepository;
        this.purchaseOrderLineRepository = purchaseOrderLineRepository;
        this.goodsReceiptLineRepository = goodsReceiptLineRepository;
        this.supplierInvoiceLineRepository = supplierInvoiceLineRepository;
        this.salesOrderLineRepository = salesOrderLineRepository;
        this.quoteLineRepository = quoteLineRepository;
    }
    @Transactional(readOnly = true)
    public List<ItemListItemView> findAll(Long tenantId) {
        return itemRepository.findAll(
                org.springframework.data.jpa.domain.Specification
                        .where((root, query, cb) -> cb.equal(root.get("tenantId"), tenantId)),
                Sort.by(Sort.Direction.ASC, "name")
        ).stream().map(this::toListItemView).toList();
    }

    @Transactional(readOnly = true)
    public ItemDetailView getDetail(Long tenantId, Long id) {
        Item item = itemRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new NotFoundException("Articolo non trovato"));
        return toDetailView(item);
    }

    @Transactional(readOnly = true)
    public ItemForm getForm(Long tenantId, Long id) {
        Item item = itemRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new NotFoundException("Articolo non trovato"));

        ItemForm form = new ItemForm();
        form.setCode(item.getCode());
        form.setName(item.getName());
        form.setDescription(item.getDescription());
        form.setItemType(item.getItemType().toString());
        form.setUnitOfMeasure(item.getBaseUom().getCode());
        form.setActive(item.isActive());
        form.setTrackStock(item.isTrackStock());
        form.setTrackingMode(trackingMode(item).name());
        form.setRequireLotExpiration(item.isTrackExpiration());
        form.setBasePrice(PdfFormatUtils.formatDecimal(item.getBasePrice(),2));
        form.setPurchasePrice(
                item.getPurchasePrice() == null
                        ? ""
                        : PdfFormatUtils.formatDecimal(item.getPurchasePrice(), 2)
        );
        form.setDefaultTaxPct(PdfFormatUtils.formatDecimalTrimmed(item.getDefaultTaxPct(),2));
        return form;
    }

    public Long create(Long tenantId, ItemForm form) {
        String code = normalizeCode(form.getCode());

        if (itemRepository.existsByTenantIdAndCode(tenantId, code)) {
            throw new BusinessException("Esiste già un articolo con questo codice.");
        }

        Item item = new Item();
        item.setTenantId(tenantId);
        applyForm(item, form);
        InventoryTrackingType tracking = requestedTracking(form);
        if (tracking != InventoryTrackingType.NONE) {
            requireTrackingSetupAccess(tenantId);
            if (!item.isTrackStock()) {
                throw new BusinessException("La tracciabilità di magazzino è riservata ai prodotti.");
            }
            item.setTrackingType(tracking);
            item.setTrackExpiration(form.isRequireLotExpiration());
        } else if (form.isRequireLotExpiration()) {
            throw new BusinessException("Seleziona Lotti o Numeri di serie per rendere obbligatoria la scadenza.");
        }
        item.setCode(code);

        return itemRepository.save(item).getId();
    }

    @Transactional(readOnly = true)
    public boolean canConfigureLots(Long tenantId) {
        return hasProfessionalWarehouseAccess(tenantId);
    }

    @Transactional(readOnly = true)
    public boolean hasProfessionalWarehouseAccess(Long tenantId) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return tenantId != null && authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream().anyMatch(a ->
                        "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_WAREHOUSE".equals(a.getAuthority()))
                && tenantRepository != null && tenantRepository.findById(tenantId)
                        .map(t -> t.isSubscriptionActive()
                                && "PROFESSIONAL".equalsIgnoreCase(t.getSubscriptionPlan()))
                        .orElse(false);
    }

    private static InventoryTrackingType requestedTracking(ItemForm form) {
        String mode = form.getTrackingMode();
        if (mode == null || mode.isBlank()) {
            return form.isTrackLots() ? InventoryTrackingType.LOT : InventoryTrackingType.NONE;
        }
        try {
            InventoryTrackingType tracking = InventoryTrackingType.valueOf(mode);
            if (form.isTrackLots() && tracking != InventoryTrackingType.LOT) {
                throw new BusinessException("Seleziona una sola modalità di tracciabilità.");
            }
            return tracking;
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Modalità di tracciabilità non valida.");
        }
    }

    private void requireTrackingSetupAccess(Long tenantId) {
        if (!hasProfessionalWarehouseAccess(tenantId)) {
            throw new AccessDeniedException("Configurazione tracciabilità riservata al piano Professional attivo.");
        }
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void update(Long tenantId, Long id, ItemForm form) {
        Item item = itemRepository.findByTenantIdAndIdForUpdate(tenantId, id)
                .orElseThrow(() -> new NotFoundException("Articolo non trovato"));

        String code = normalizeCode(form.getCode());
        itemRepository.findByTenantIdAndCode(tenantId, code)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new BusinessException("Esiste già un articolo con questo codice.");
                });

        if (form.getTrackingMode() != null || form.isTrackLots() || form.isRequireLotExpiration()) {
            applyTrackingUpdate(tenantId, item, form);
        }
        applyForm(item, form);
        item.setCode(code);

        itemRepository.save(item);
    }

    @Transactional(readOnly = true)
    public boolean hasInventoryTrackingHistory(Long tenantId, Long itemId) {
        return inventoryMovementRepository.existsByTenantIdAndItemId(tenantId, itemId)
                || inventoryLotRepository.existsByTenantIdAndItemId(tenantId, itemId)
                || inventorySerialRepository.existsByTenantIdAndItemId(tenantId, itemId);
    }

    private void applyTrackingUpdate(Long tenantId, Item item, ItemForm form) {
        InventoryTrackingType requested = requestedTracking(form);
        boolean requiresExpiration = form.isRequireLotExpiration();
        if (requested == trackingMode(item) && requiresExpiration == item.isTrackExpiration()) {
            return;
        }
        requireTrackingSetupAccess(tenantId);
        if (requested == InventoryTrackingType.NONE && requiresExpiration) {
            throw new BusinessException("Seleziona Lotti o Numeri di serie per rendere obbligatoria la scadenza.");
        }
        if (requested != InventoryTrackingType.NONE && !"PRODUCT".equalsIgnoreCase(
                form.getItemType() == null ? "" : form.getItemType().trim())) {
            throw new BusinessException("La tracciabilità di magazzino è riservata ai prodotti.");
        }
        if (hasInventoryTrackingHistory(tenantId, item.getId())) {
            throw new BusinessException("La tracciabilità è bloccata perché l’articolo ha già movimenti, lotti o seriali.");
        }
        item.setTrackingType(requested);
        item.setTrackExpiration(requiresExpiration);
    }

    private static InventoryTrackingType trackingMode(Item item) {
        return item.getTrackingType() == null ? InventoryTrackingType.NONE : item.getTrackingType();
    }

    private void applyForm(Item item, ItemForm form) {

        String itemType = form.getItemType() == null
                ? ""
                : form.getItemType()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!"PRODUCT".equals(itemType)
                && !"SERVICE".equals(itemType)) {
            throw new BusinessException(
                    "Tipo articolo non valido."
            );
        }

        item.setName(form.getName().trim());
        item.setDescription(form.getDescription());
        if (item.getTrackingType() != null && item.getTrackingType() != InventoryTrackingType.NONE
                && !"PRODUCT".equals(itemType)) {
            throw new BusinessException("Un articolo con tracciabilità deve restare un prodotto.");
        }
        item.setItemType(ItemType.valueOf(itemType));

        String uomCode = form.getUnitOfMeasure() == null
                ? ""
                : form.getUnitOfMeasure()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (uomCode.isEmpty()) {
            throw new BusinessException(
                    "Unità di misura obbligatoria."
            );
        }

        UnitOfMeasure baseUom = unitOfMeasureRepository
                .findByTenantAndCodeForUpdate(
                        item.getTenantId(),
                        uomCode
                )
                .orElseThrow(() ->
                        new BusinessException(
                                "Unità di misura non valida: "
                                        + uomCode
                        )
                );

        UnitOfMeasure currentBaseUom = item.getBaseUom();

        boolean baseUomChanged = currentBaseUom == null
                || !currentBaseUom.getId().equals(baseUom.getId());

        boolean reactivatingItem = form.isActive() && !item.isActive();
        if ((baseUomChanged || reactivatingItem) && !baseUom.isActive()) {
            throw new BusinessException(
                    "Non è possibile selezionare un'unità di misura inattiva."
            );
        }

        if (currentBaseUom != null && baseUomChanged
                && inventoryMovementRepository.existsByTenantIdAndItemId(
                        item.getTenantId(),
                        item.getId()
                )) {

            throw new BusinessException(
                    "Non è possibile modificare l'unità di misura base "
                            + "di un articolo con movimenti di magazzino."
            );
        }

        if (currentBaseUom != null && baseUomChanged
                && itemUomRepository.existsByTenantIdAndItemId(
                        item.getTenantId(),
                        item.getId()
                )) {

            throw new BusinessException(
                    "Non è possibile modificare l'unità di misura base "
                            + "di un articolo con unità alternative configurate."
            );
        }


        if (currentBaseUom != null && baseUomChanged) {
            Long tenantId = item.getTenantId();
            Long itemId = item.getId();

            boolean usedInDocuments =
                    purchaseOrderLineRepository.existsByTenantIdAndItemId(
                            tenantId, itemId)
                    || goodsReceiptLineRepository.existsByTenantIdAndItemId(
                            tenantId, itemId)
                    || supplierInvoiceLineRepository.existsByTenantIdAndItemId(
                            tenantId, itemId)
                    || salesOrderLineRepository.existsByTenantIdAndItemId(
                            tenantId, itemId)
                    || quoteLineRepository.existsByTenantIdAndItemId(
                            tenantId, itemId);

            if (usedInDocuments) {
                throw new BusinessException(
                        "Non è possibile modificare l'unità di misura base "
                                + "di un articolo già utilizzato in documenti gestionali."
                );
            }
        }

        item.setBaseUom(baseUom);

        item.setActive(form.isActive());

        item.setBasePrice(
                NumberInputUtils.parseMoney(
                        form.getBasePrice(),
                        "base price"
                )
        );

        String purchasePriceInput = form.getPurchasePrice();

        if (purchasePriceInput == null || purchasePriceInput.trim().isEmpty()) {
            item.setPurchasePrice(null);
        } else {
            BigDecimal purchasePrice = NumberInputUtils.parseMoney(
                    purchasePriceInput,
                    "Prezzo di acquisto"
            );

            if (purchasePrice == null
                    || purchasePrice.signum() < 0
                    || purchasePrice.scale() > 2
                    || purchasePrice.precision() - purchasePrice.scale() > 13) {
                throw new BusinessException(
                        "Il prezzo di acquisto deve essere non negativo, "
                                + "con massimo 13 cifre intere e 2 decimali."
                );
            }

            item.setPurchasePrice(purchasePrice);
        }

        item.setDefaultTaxPct(
                NumberInputUtils.parsePercentage(
                        form.getDefaultTaxPct(),
                        "Tax Pct"
                )
        );
    }

    private String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private ItemListItemView toListItemView(Item item) {
        ItemListItemView v = new ItemListItemView();
        v.setId(item.getId());
        v.setCode(item.getCode());
        v.setName(item.getName());
        v.setItemType(item.getItemType().toString());
        v.setUnitOfMeasure(item.getBaseUom().getCode());
        v.setActive(item.isActive());
        v.setTrackStock(item.isTrackStock());
        v.setFormattedBasePrice(item.getBasePrice() != null ? PdfFormatUtils.formatDecimal(item.getBasePrice(),2) : "-");
        v.setFormattedDefaultTaxPct(item.getDefaultTaxPct() != null ? PdfFormatUtils.formatDecimal(item.getDefaultTaxPct(), 0) + "%" : "-");
        return v;
    }

    private ItemDetailView toDetailView(Item item) {
        ItemDetailView v = new ItemDetailView();
        v.setId(item.getId());
        v.setCode(item.getCode());
        v.setName(item.getName());
        v.setDescription(item.getDescription());
        v.setItemType(item.getItemType().toString());
        v.setUnitOfMeasure(item.getBaseUom().getCode());
        v.setActive(item.isActive());
        v.setTrackStock(item.isTrackStock());
        v.setStockManaged(item.isTrackStock());
        v.setTrackingType(item.getTrackingType());
        v.setFormattedBasePrice(item.getBasePrice() != null ? PdfFormatUtils.formatDecimal(item.getBasePrice(),2) + " €" : "-");
        v.setFormattedPurchasePrice(
                item.getPurchasePrice() != null
                        ? PdfFormatUtils.formatDecimal(item.getPurchasePrice(), 2) + " €"
                        : "Non impostato"
        );
        v.setFormattedDefaultTaxPct(item.getDefaultTaxPct() != null ? PdfFormatUtils.formatDecimalTrimmed(item.getDefaultTaxPct(),2) + "%" : "-");
        if (item.isTrackStock()) {
            var currentStock = inventoryLedgerWebService.calculateCurrentStock(item.getTenantId(), item.getId());
            v.setFormattedStockBalance(
                    PdfFormatUtils.formatDecimal(currentStock == null ? BigDecimal.ZERO : currentStock, 0)
            );
        } else {
            v.setFormattedStockBalance("-");
        }
        return v;
    }

    @Transactional(readOnly = true)
    public java.util.List<ItemOptionView> findOptions(Long tenantId) {
        return itemRepository.findByTenantIdAndActiveTrueOrderByNameAsc(tenantId)
                .stream()
                .map(item -> {
                    ItemOptionView v = new ItemOptionView();
                    v.setId(item.getId());
                    v.setCode(item.getCode());
                    v.setName(item.getName());
                    v.setItemType(item.getItemType().toString());
                    v.setUnitOfMeasure(item.getBaseUom().getCode());
                    v.setLabel(item.getCode() + " - " + item.getName() + " (" + item.getItemType() + ")");
                    return v;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ItemAutocompleteView getAutocompleteData(Long tenantId, Long itemId) {
        var item = itemRepository.findByTenantIdAndId(tenantId, itemId)
                .orElseThrow(() -> new com.gestiva.common.exception.NotFoundException("Articolo non trovato"));

        ItemAutocompleteView view = new ItemAutocompleteView();
        view.setId(item.getId());
        view.setCode(item.getCode());
        view.setName(item.getName());
        view.setDescription(item.getDescription());
        var baseUom = item.getBaseUom();

        if (baseUom == null || !baseUom.isActive()) {
            throw new BusinessException(
                    "L'articolo non dispone di un'unità di misura base attiva."
            );
        }

        view.setUnitOfMeasure(baseUom.getCode());
        view.setBaseUomId(baseUom.getId());

        // L'unità base è sempre disponibile per gli acquisti
        // quando è attiva e correttamente configurata.
        PurchaseUomOptionView baseOption = new PurchaseUomOptionView();
        baseOption.setUomId(baseUom.getId());
        baseOption.setCode(baseUom.getCode());
        baseOption.setName(baseUom.getName());
        baseOption.setConversionFactor(
                BigDecimal.ONE.setScale(6)
        );
        baseOption.setDecimalPlaces(baseUom.getDecimalPlaces());

        java.util.List<PurchaseUomOptionView> purchaseOptions =
                new java.util.ArrayList<>();

        purchaseOptions.add(baseOption);

        var alternatives =
                itemUomRepository.findByTenantIdAndItemIdOrderByIdAsc(
                        tenantId,
                        item.getId()
                );

        for (var alternative : alternatives) {
            if (!alternative.isActive()
                    || !alternative.isPurchaseUom()) {
                continue;
            }

            var alternativeUom = alternative.getUom();

            if (alternativeUom == null
                    || !alternativeUom.isActive()
                    || alternativeUom.getDimension()
                            != baseUom.getDimension()) {
                continue;
            }

            // Evita di duplicare l'unità base.
            if (alternativeUom.getId().equals(baseUom.getId())) {
                continue;
            }

            BigDecimal factor = alternative.getConversionFactor();

            if (factor == null
                    || factor.compareTo(BigDecimal.ZERO) <= 0
                    || factor.stripTrailingZeros().scale() > 6
                    || factor.precision() - factor.scale() > 13) {
                continue;
            }

            PurchaseUomOptionView option =
                    new PurchaseUomOptionView();

            option.setUomId(alternativeUom.getId());
            option.setCode(alternativeUom.getCode());
            option.setName(alternativeUom.getName());
            option.setConversionFactor(
                    factor.setScale(
                            6,
                            java.math.RoundingMode.UNNECESSARY
                    )
            );
            option.setDecimalPlaces(
                    alternativeUom.getDecimalPlaces()
            );

            purchaseOptions.add(option);
        }

        view.setPurchaseUomOptions(purchaseOptions);

        // UOM disponibili per le vendite:
        // unità base + sole alternative attive abilitate alla vendita.
        java.util.List<SalesUomOptionView> salesOptions =
                new java.util.ArrayList<>();

        SalesUomOptionView salesBaseOption = new SalesUomOptionView();
        salesBaseOption.setUomId(baseUom.getId());
        salesBaseOption.setCode(baseUom.getCode());
        salesBaseOption.setName(baseUom.getName());
        salesBaseOption.setConversionFactor(
                BigDecimal.ONE.setScale(6)
        );
        salesBaseOption.setDecimalPlaces(baseUom.getDecimalPlaces());
        salesOptions.add(salesBaseOption);

        for (var alternative : alternatives) {
            if (!alternative.isActive() || !alternative.isSalesUom()) {
                continue;
            }

            var salesUom = alternative.getUom();

            if (salesUom == null
                    || !salesUom.isActive()
                    || baseUom.getId().equals(salesUom.getId())) {
                continue;
            }

            BigDecimal salesFactor = alternative.getConversionFactor();

            if (salesFactor == null
                    || salesFactor.compareTo(BigDecimal.ZERO) <= 0
                    || salesFactor.stripTrailingZeros().scale() > 6
                    || salesFactor.precision() - salesFactor.scale() > 13) {
                continue;
            }

            SalesUomOptionView salesOption = new SalesUomOptionView();
            salesOption.setUomId(salesUom.getId());
            salesOption.setCode(salesUom.getCode());
            salesOption.setName(salesUom.getName());
            salesOption.setConversionFactor(
                    salesFactor.setScale(
                            6,
                            java.math.RoundingMode.UNNECESSARY
                    )
            );
            salesOption.setDecimalPlaces(salesUom.getDecimalPlaces());

            salesOptions.add(salesOption);
        }

        view.setSalesUomOptions(salesOptions);

        view.setItemType(item.getItemType().toString());
        view.setBasePrice(item.getBasePrice());
        view.setPurchasePrice(item.getPurchasePrice());
        view.setDefaultTaxPct(item.getDefaultTaxPct());
        return view;
    }

    public Page<ItemListItemView> findPage(Long tenantId, int page, int size, String q, String status) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Order.asc("code")));
        Specification<Item> spec = Specification.where(byTenant(tenantId))
                .and(bySearch(q))
                .and(byStatus(status));
        return itemRepository.findAll(spec, pageable).map(this::toListItemViewItem);
    }

    private Specification<Item> byTenant(Long tenantId) {
        return (root, query, cb) -> cb.equal(root.get("tenantId"), tenantId);
    }
    private Specification<Item> bySearch(String q) {
        if (q == null || q.trim().isEmpty()) {
            return null;
        }
        String like = "%" + q.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("code")), like),
                cb.like(cb.lower(root.get("name")), like)
        );
    }
    private Specification<Item> byStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return (root, query, cb) -> {
            if ("ACTIVE".equalsIgnoreCase(status)) {
                return cb.isTrue(root.get("active"));
            }
            if ("INACTIVE".equalsIgnoreCase(status)) {
                return cb.isFalse(root.get("active"));
            }
            return null;
        };
    }

    private ItemListItemView toListItemViewItem(Item item) {
        ItemListItemView v = new ItemListItemView();
        v.setId(item.getId());
        v.setCode(item.getCode());
        v.setName(item.getName());
        v.setItemType(item.getItemType().toString());
        v.setTrackStock(item.isTrackStock());
        v.setActive(item.isActive());
        v.setUnitOfMeasure(item.getBaseUom().getCode());
        v.setFormattedBasePrice(item.getBasePrice() != null ? PdfFormatUtils.formatDecimal(item.getBasePrice(),2) : "-");
        v.setFormattedDefaultTaxPct(item.getDefaultTaxPct() != null ? PdfFormatUtils.formatDecimalTrimmed(item.getDefaultTaxPct(),2) + "%" : "-");
        return v;
    }

    public List<ItemOptionView> findStockManagedOptions(Long tenantId) {
        return itemRepository.findByTenantIdAndActiveTrueOrderByCodeAsc(tenantId).stream()
                .filter(Item::isTrackStock)
                .map(item -> {
                    ItemOptionView v = new ItemOptionView();
                    v.setId(item.getId());
                    v.setLabel(item.getCode() + " - " + item.getName());
                    return v;
                })
                .toList();
    }
}