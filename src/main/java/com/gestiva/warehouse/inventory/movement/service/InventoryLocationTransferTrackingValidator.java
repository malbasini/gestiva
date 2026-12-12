package com.gestiva.warehouse.inventory.movement.service;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.warehouse.item.entity.InventoryTrackingType;
import com.gestiva.warehouse.item.entity.Item;
import com.gestiva.warehouse.item.repository.ItemRepository;
import com.gestiva.warehouse.tracking.entity.InventoryLot;
import com.gestiva.warehouse.tracking.repository.InventoryLotRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.time.LocalDate;

/**
 * GESTIVA ERP V2 - OBS-08.
 *
 * Validazione anagrafica della tracciabilita inventariale
 * per un nuovo trasferimento atomico tra ubicazioni.
 *
 * Regole:
 *
 * NONE   - ammette esclusivamente lotId null.
 * LOT    - richiede un lotto attivo del tenant e articolo.
 * SERIAL - non abilitato nella presente fase.
 *
 * La scadenza del lotto non impedisce un trasferimento
 * fisico interno tra ubicazioni.
 *
 * Il chiamante deve avere gia acquisito il lock del
 * magazzino nel corretto contesto tenant/company.
 *
 * Il lotto viene recuperato con lock pessimistico.
 * Il lock rimane attivo fino alla conclusione della
 * transazione di posting.
 *
 * Non verifica la disponibilita inventariale.
 * Non esegue scritture.
 * Non rivalida i trasferimenti POSTED gia registrati.
 */
@Component
public class InventoryLocationTransferTrackingValidator {

    private final ItemRepository itemRepository;

    private final InventoryLotRepository lotRepository;

    public InventoryLocationTransferTrackingValidator(
            ItemRepository itemRepository,
            InventoryLotRepository lotRepository) {

        this.itemRepository = Objects.requireNonNull(
                itemRepository,
                "itemRepository"
        );

        this.lotRepository = Objects.requireNonNull(
                lotRepository,
                "lotRepository"
        );
    }

    /**
     * Valida la configurazione di tracking e, quando
     * necessario, acquisisce il lock del lotto richiesto.
     *
     * Non apre una nuova transazione: partecipa
     * obbligatoriamente alla transazione del chiamante.
     */
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public void validateNewPosting(
            Long tenantId,
            Long companyId,
            Long itemId,
            Long lotId) {
        validateNewPosting(tenantId, companyId, itemId, lotId, null);
    }

    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void validateNewPosting(Long tenantId, Long companyId, Long itemId, Long lotId, LocalDate deliveryDate) {

        // Validazione formale prima di ogni accesso
        // ai repository.

        requirePositiveId(tenantId, "Tenant");
        requirePositiveId(companyId, "Società");

        requirePositiveId(itemId, "Articolo");

        if (lotId != null) {
            requirePositiveId(lotId, "Lotto");
        }

        // Recupero dell'articolo nel tenant richiesto.

        Item item = itemRepository
                .findByTenantIdAndIdForUpdate(tenantId, itemId)
                .orElseThrow(() -> new BusinessException(
                        "Articolo non trovato nel tenant."
                ));

        // Controllo difensivo del contesto restituito.

        if (!Objects.equals(tenantId, item.getTenantId())
                || !Objects.equals(itemId, item.getId())) {

            throw new BusinessException(
                    "Articolo fuori dal contesto richiesto."
            );
        }

        if (!item.isActive()) {

            throw new BusinessException(
                    "Non e' possibile trasferire "
                    + "un articolo inattivo."
            );
        }

        if (!item.isTrackStock()) {

            throw new BusinessException(
                    "L'articolo non e' gestito a magazzino."
            );
        }

        InventoryTrackingType tracking =
                item.getTrackingType();

        if (tracking == null) {

            throw new BusinessException(
                    "Modalita di tracciabilita "
                    + "dell'articolo non configurata."
            );
        }

        switch (tracking) {

            case NONE -> validateNone(lotId);

            case LOT -> validateLot(
                    tenantId, companyId, itemId, lotId, deliveryDate
            );

            case SERIAL -> throw new BusinessException(
                    "I trasferimenti con numeri seriali "
                    + "non sono ancora abilitati."
            );

            default -> throw new BusinessException(
                    "Modalita di tracciabilita "
                    + "non supportata."
            );
        }
    }

    private static void validateNone(Long lotId) {

        if (lotId != null) {

            throw new BusinessException(
                    "Non e' consentito indicare un lotto "
                    + "per un articolo senza tracciabilita."
            );
        }
    }

    private void validateLot(
            Long tenantId,
            Long companyId,
            Long itemId,
            Long lotId, LocalDate deliveryDate) {

        if (lotId == null) {

            throw new BusinessException(
                    "Il lotto e' obbligatorio per "
                    + "l'articolo selezionato."
            );
        }

        // Il lock del magazzino deve precedere
        // il lock anagrafico del lotto.

        InventoryLot lot = lotRepository
                .findByTenantIdAndCompanyIdAndItemIdAndIdForUpdate(
                        tenantId, companyId,
                        itemId,
                        lotId
                )
                .orElseThrow(() -> new BusinessException(
                        "Lotto non trovato per "
                        + "l'articolo selezionato."
                ));

        // Controlli difensivi sul risultato del repository.
        // La disponibilita per company/warehouse/location
        // viene verificata successivamente.

        Item lotItem = lot.getItem();

        if (!Objects.equals(lotId, lot.getId())
                || !Objects.equals(companyId, lot.getCompanyId())
                || !Objects.equals(
                        tenantId,
                        lot.getTenantId()
                )
                || lotItem == null
                || !Objects.equals(
                        itemId,
                        lotItem.getId()
                )
                || !Objects.equals(
                        tenantId,
                        lotItem.getTenantId()
                )) {

            throw new BusinessException(
                    "Lotto fuori dal contesto "
                    + "tenant/società/articolo richiesto."
            );
        }

        if (!lot.isActive()) {

            throw new BusinessException(
                    "Non e' possibile registrare "
                    + "un nuovo trasferimento "
                    + "per un lotto inattivo."
            );
        }

        if (deliveryDate != null && lot.getExpirationDate() != null
                && lot.getExpirationDate().isBefore(deliveryDate)) {
            throw new BusinessException("Il lotto " + lot.getLotCode() + " è scaduto alla data del DDT.");
        }
    }

    private static void requirePositiveId(
            Long value,
            String label) {

        if (value == null || value <= 0) {

            throw new BusinessException(
                    label + " non valido."
            );
        }
    }
}
