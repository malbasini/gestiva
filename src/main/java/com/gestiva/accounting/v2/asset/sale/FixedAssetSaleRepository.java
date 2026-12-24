package com.gestiva.accounting.v2.asset.sale;

import org.springframework.data.repository.Repository;
import java.util.List;
import java.util.Optional;

/** Intentionally exposes no save/delete or unscoped lookup. */
public interface FixedAssetSaleRepository extends Repository<FixedAssetSale, Long> {
    Optional<FixedAssetSale> findByTenantIdAndCompanyIdAndId(Long tenantId, Long companyId, Long id);
    Optional<FixedAssetSale> findByTenantIdAndCompanyIdAndOperationKey(Long tenantId, Long companyId, String operationKey);
    Optional<FixedAssetSale> findByTenantIdAndCompanyIdAndInvoiceId(Long tenantId, Long companyId, Long invoiceId);
    Optional<FixedAssetSale> findByTenantIdAndCompanyIdAndAssetIdAndReversalEntryIdIsNull(Long tenantId, Long companyId, Long assetId);
    List<FixedAssetSale> findByTenantIdAndCompanyIdAndAssetIdOrderBySaleDateDescIdDesc(Long tenantId, Long companyId, Long assetId);
}
