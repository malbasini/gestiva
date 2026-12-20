package com.gestiva.accounting.v2.asset;

import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountRole;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountOption;
import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.Category;
import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FixedAssetUiPreviewTest {
    private final FixedAssetService assets = mock(FixedAssetService.class);
    private final FixedAssetCategoryService categories = mock(FixedAssetCategoryService.class);
    private final FixedAssetController controller = new FixedAssetController(assets, categories);

    private Category category(long loss) {
        return new Category(1, "MAC", "Macchinari", "", 120, "STRAIGHT_LINE",
                11, 12, 13, 14, loss, true);
    }

    private void invoice(Long linkedAsset, Category c) {
        var line = new FixedAssetService.InvoiceLine(7, "SI-00007",
                LocalDate.of(2026, 12, 20), 8, 1, "Prova",
                new BigDecimal("6000.00"), linkedAsset);
        when(assets.view(0, 7L, null)).thenReturn(new FixedAssetService.Page(
                List.of(), false, List.of(line), null, List.of(), null, List.of(), List.of()));
        when(assets.invoiceEligibility(7)).thenReturn(new FixedAssetService.InvoiceEligibility(
                "SI-00007", "EUR", 1, List.of()));
        when(categories.listActive()).thenReturn(List.of(c));
        when(categories.listAccounts(AccountRole.ASSET)).thenReturn(List.of(new AccountOption(11,"1500","Immobilizzazioni")));
        when(categories.listAccounts(AccountRole.FUND)).thenReturn(List.of(new AccountOption(12,"1590","Fondo")));
        when(categories.listAccounts(AccountRole.EXPENSE)).thenReturn(List.of(new AccountOption(13,"5400","Ammortamenti")));
        when(categories.listAccounts(AccountRole.GAIN)).thenReturn(List.of(new AccountOption(14,"4500","Plusvalenze")));
        when(categories.listAccounts(AccountRole.LOSS)).thenReturn(List.of(new AccountOption(15,"5500","Minusvalenze")));
        when(assets.invoicePurchaseAccountLabel(7)).thenReturn("5100 - Acquisti merci");
    }

    @Test
    void eligiblePreviewUsesAuthorizedCategoryAndOriginalCostAccount() {
        invoice(null, category(15));
        ExtendedModelMap model = new ExtendedModelMap();
        assertEquals("accounting/v2/fixed-assets", controller.list(0,7L,null,model));
        assertEquals(Map.of(1L,"1500 - Immobilizzazioni"), model.get("invoiceDebitLabels"));
        assertEquals("5100 - Acquisti merci", model.get("invoiceSourceLabel"));
        assertNull(model.get("invoicePreviewError"));
    }

    @Test
    void categoryWithDuplicateAccountsIsNotPreviewable() {
        invoice(null, category(13));
        ExtendedModelMap model = new ExtendedModelMap();
        controller.list(0,7L,null,model);
        assertEquals(Map.of(), model.get("invoiceDebitLabels"));
    }

    @Test
    void categoryWithUnauthorizedAccountIsNotPreviewable() {
        invoice(null, category(99));
        ExtendedModelMap model = new ExtendedModelMap();
        controller.list(0,7L,null,model);
        assertEquals(Map.of(), model.get("invoiceDebitLabels"));
    }

    @Test
    void alreadyCapitalizedLineDoesNotRequestPreviewAccount() {
        invoice(55L, category(15));
        ExtendedModelMap model = new ExtendedModelMap();
        controller.list(0,7L,null,model);
        verify(assets, never()).invoicePurchaseAccountLabel(7);
        assertNull(model.get("invoiceSourceLabel"));
    }

    @Test
    void invalidOriginalEntryExposesBusinessMessageWithoutPosting() {
        invoice(null, category(15));
        when(assets.invoicePurchaseAccountLabel(7)).thenThrow(new BusinessException("Scrittura fattura non verificabile."));
        ExtendedModelMap model = new ExtendedModelMap();
        controller.list(0,7L,null,model);
        assertEquals("Scrittura fattura non verificabile.", model.get("invoicePreviewError"));
        assertNull(model.get("invoiceSourceLabel"));
        verify(assets, never()).capitalize(anyLong(), anyLong(), anyString(), any(LocalDate.class), any(), any());
    }
}
