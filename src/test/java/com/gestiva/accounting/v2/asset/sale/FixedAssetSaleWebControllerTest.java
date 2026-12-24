package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.FixedAssetService;
import com.gestiva.common.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FixedAssetSaleWebControllerTest {
    private final FixedAssetSaleWebQuery query=mock(FixedAssetSaleWebQuery.class);
    private final FixedAssetSalePostingService posting=mock(FixedAssetSalePostingService.class);
    private final FixedAssetSaleReversalService reversal=mock(FixedAssetSaleReversalService.class);
    private final FixedAssetSaleController controller=new FixedAssetSaleController(query,posting,reversal);
    private final ExtendedModelMap model=new ExtendedModelMap();
    private final RedirectAttributesModelMap redirect=new RedirectAttributesModelMap();
    private static final String PAGE="accounting/v2/fixed-asset-sales";
    private static final String DETAIL="redirect:/v2/accounts/fixed-assets/sales/{assetId}";
    private static final String REGISTRY="redirect:/v2/accounts/fixed-assets";

    @BeforeEach void setup() {
        when(query.scope()).thenReturn("1:11");
        var asset=mock(FixedAssetService.Asset.class);
        when(asset.id()).thenReturn(401L);
        when(query.page(401)).thenReturn(new FixedAssetSaleWebQuery.Page(asset,List.of(),List.of(),"1:11"));
    }
    private FixedAssetSaleController.Form form(String scope,String net,String vat) {
        return new FixedAssetSaleController.Form("key-401",scope,"1","2026-02-15",net,vat,"Collaudo");
    }
    @Test void getProducesUniqueOperationKeyWithoutWriting() {
        assertEquals(PAGE,controller.get(401,model,redirect));
        var one=(FixedAssetSaleController.Form)model.get("form");
        assertEquals("1:11",one.scope());
        controller.get(401,model,redirect);
        var two=(FixedAssetSaleController.Form)model.get("form");
        assertNotEquals(one.operationKey(),two.operationKey());
        verifyNoInteractions(posting,reversal);
    }
    @Test void salePassesCanonicalItalianValuesAndKey() {
        when(posting.post(any())).thenReturn(new FixedAssetSalePostingService.Result(33,false));
        assertEquals(DETAIL,controller.sell(401,form("1:11","1.000,25","22,00"),true,model,redirect));
        var captor=ArgumentCaptor.forClass(FixedAssetSaleRequest.class);
        verify(posting).post(captor.capture());
        var r=captor.getValue();
        assertEquals(401,r.assetId()); assertEquals(1,r.customerId());
        assertEquals(new BigDecimal("1000.25"),r.proceedsNet()); assertEquals(new BigDecimal("22.00"),r.taxPct());
        assertEquals("key-401",r.operationKey());
        assertTrue(redirect.getFlashAttributes().containsKey("successMessage"));
    }
    @Test void saleReplayKeepsSuccessWithoutDuplicateRequestConstruction() {
        when(posting.post(any())).thenReturn(new FixedAssetSalePostingService.Result(33,true));
        assertEquals(DETAIL,controller.sell(401,form("1:11","100","0"),true,model,redirect));
        assertEquals("Cessione già registrata.",redirect.getFlashAttributes().get("successMessage"));
    }
    @Test void wrongCompanyFormDoesNotCallPosting() {
        assertEquals(REGISTRY,controller.sell(401,form("1:12","100","22"),true,model,redirect));
        verifyNoInteractions(posting,reversal);
    }
    @Test void saleRequiresExplicitConfirmation() {
        assertEquals(PAGE,controller.sell(401,form("1:11","100","22"),false,model,redirect));
        verifyNoInteractions(posting,reversal); assertNotNull(model.get("errorMessage"));
    }
    @Test void rejectsInvalidItalianAmountAndKeepsKey() {
        var f=form("1:11","10.25","22");
        assertEquals(PAGE,controller.sell(401,f,true,model,redirect));
        assertSame(f,model.get("form")); verifyNoInteractions(posting,reversal);
    }
    @Test void blankVatDoesNotImplicitlyBecomeZero() {
        assertEquals(PAGE,controller.sell(401,form("1:11","100",""),true,model,redirect));
        verifyNoInteractions(posting,reversal);
    }
    @Test void reverseRequiresScopedSaleAndCallsDedicatedService() {
        when(reversal.reverse(any())).thenReturn(new FixedAssetSaleReversalService.Result(33,34,35,36,false));
        assertEquals(DETAIL,controller.reverse(401,33,"1:11","2026-02-20","Collaudo storno",true,redirect));
        verify(query).requireSaleForAsset(401,33);
        verify(reversal).reverse(new FixedAssetSaleReversalRequest(33,LocalDate.of(2026,2,20),"Collaudo storno"));
        verifyNoInteractions(posting);
    }
    @Test void wrongAssetCannotReverseAnotherSale() {
        doThrow(new BusinessException("Cessione non disponibile")).when(query).requireSaleForAsset(401,33);
        assertEquals(DETAIL,controller.reverse(401,33,"1:11","2026-02-20","Collaudo",true,redirect));
        verifyNoInteractions(reversal,posting); assertNotNull(redirect.getFlashAttributes().get("errorMessage"));
    }
    @Test void reverseRequiresConfirmationAndCurrentScope() {
        assertEquals(DETAIL,controller.reverse(401,33,"1:11","2026-02-20","Collaudo",false,redirect));
        assertEquals(REGISTRY,controller.reverse(401,33,"1:12","2026-02-20","Collaudo",true,redirect));
        verify(query,never()).requireSaleForAsset(anyLong(),anyLong());verifyNoInteractions(posting,reversal);
    }
}
