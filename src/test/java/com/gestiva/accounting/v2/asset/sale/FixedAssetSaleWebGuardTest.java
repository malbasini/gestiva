package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.FixedAssetCategoryService;
import com.gestiva.accounting.v2.asset.FixedAssetService;
import com.gestiva.accounting.v2.journal.service.JournalEntryService;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FixedAssetSaleWebGuardTest {
    private final JdbcTemplate jdbc=mock(JdbcTemplate.class);
    private final TenantContext tenant=mock(TenantContext.class);
    private final CompanyContext company=mock(CompanyContext.class);
    private final JournalEntryService journal=mock(JournalEntryService.class);
    private final FixedAssetService assets=new FixedAssetService(jdbc,journal,tenant,company,mock(FixedAssetCategoryService.class));
    private final FixedAssetSaleRepository repository=mock(FixedAssetSaleRepository.class);
    private final FixedAssetService assetViews=mock(FixedAssetService.class);
    private final FixedAssetSaleWebQuery query=new FixedAssetSaleWebQuery(assetViews,repository,jdbc,tenant,company);

    @BeforeEach void scope() {
        when(tenant.getCurrentTenantId()).thenReturn(1L);
        when(company.requireCurrentCompanyId()).thenReturn(11L);
    }

    private void assetExists() {
        var a=mock(FixedAssetService.Asset.class);
        when(jdbc.query(anyString(),ArgumentMatchers.<RowMapper<FixedAssetService.Asset>>any(),eq(1L),eq(11L),eq(401L))).thenReturn(List.of(a));
    }

    @Test void ordinaryDisposalCannotReplayActiveSale() {
        assetExists();
        when(jdbc.queryForObject(contains("active_asset_id"),eq(Long.class),eq(1L),eq(11L),eq(401L))).thenReturn(1L);
        var e=assertThrows(BusinessException.class,()->assets.disposeWithoutProceeds(401,LocalDate.of(2026,1,1)));
        assertTrue(e.getMessage().contains("cessione"));
        verifyNoInteractions(journal);
    }

    @Test void ordinaryReversalCannotReverseSaleJournal() {
        assetExists();
        when(jdbc.queryForObject(contains("sale_entry_id"),eq(Long.class),eq(1L),eq(11L),eq(401L),eq(62L))).thenReturn(1L);
        var e=assertThrows(BusinessException.class,()->assets.reverseDisposal(401,62));
        assertTrue(e.getMessage().contains("storno dedicato"));
        verifyNoInteractions(journal);
    }

    @Test void unavailableAssetNeverLoadsSaleHistoryOrCustomers() {
        when(assetViews.view(0,null,401L)).thenThrow(new BusinessException("Non disponibile"));
        assertThrows(BusinessException.class,()->query.page(401));
        verifyNoInteractions(repository,jdbc);
    }

    @Test void reversalRejectsAnotherAssetAndScopesRepository() {
        var sale=mock(FixedAssetSale.class);
        when(sale.getAssetId()).thenReturn(402L);
        when(repository.findByTenantIdAndCompanyIdAndId(1L,11L,33L)).thenReturn(Optional.of(sale));
        assertThrows(BusinessException.class,()->query.requireSaleForAsset(401,33));
        query.requireSaleForAsset(402,33);
        verify(repository,times(2)).findByTenantIdAndCompanyIdAndId(1L,11L,33L);
        verifyNoInteractions(jdbc);
    }
}
