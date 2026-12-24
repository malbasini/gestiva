package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.billing.invoice.entity.InvoiceOrigin;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Read-only historical snapshot. All writes will belong to the atomic sale coordinator. */
@Entity
@Immutable
@Access(AccessType.FIELD)
@Table(name = "fixed_asset_sale")
public class FixedAssetSale {
    protected FixedAssetSale() {}

    @Id
    @Column(name = "id", insertable = false, updatable = false, nullable = false)
    private Long id;

    @Column(name = "tenant_id", insertable = false, updatable = false, nullable = false)
    private Long tenantId;

    @Column(name = "company_id", insertable = false, updatable = false, nullable = false)
    private Long companyId;

    @Column(name = "asset_id", insertable = false, updatable = false, nullable = false)
    private Long assetId;

    @Column(name = "operation_key", insertable = false, updatable = false, nullable = false, length = 64)
    private String operationKey;

    @Column(name = "request_fingerprint", insertable = false, updatable = false, nullable = false, length = 32, columnDefinition = "BINARY(32)")
    private byte[] requestFingerprint;

    @Column(name = "sale_date", insertable = false, updatable = false, nullable = false)
    private LocalDate saleDate;

    @Column(name = "reason", insertable = false, updatable = false, nullable = false, length = 500)
    private String reason;

    @Column(name = "invoice_id", insertable = false, updatable = false, nullable = false)
    private Long invoiceId;

    @Column(name = "invoice_line_id", insertable = false, updatable = false, nullable = false)
    private Long invoiceLineId;

    @Enumerated(EnumType.STRING)
    @Column(name = "invoice_origin", insertable = false, updatable = false, nullable = false, length = 30)
    private InvoiceOrigin invoiceOrigin;

    @Column(name = "invoice_entry_id", insertable = false, updatable = false, nullable = false)
    private Long invoiceEntryId;

    @Column(name = "sale_entry_id", insertable = false, updatable = false, nullable = false)
    private Long saleEntryId;

    @Column(name = "currency_code", insertable = false, updatable = false, nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "historical_cost", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal historicalCost;

    @Column(name = "accumulated_depreciation", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal accumulatedDepreciation;

    @Column(name = "carrying_amount", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal carryingAmount;

    @Column(name = "proceeds_net", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal proceedsNet;

    @Column(name = "tax_pct", insertable = false, updatable = false, nullable = false, precision = 7, scale = 2)
    private BigDecimal taxPct;

    @Column(name = "tax_amount", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "invoice_total", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal invoiceTotal;

    @Column(name = "gain_amount", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal gainAmount;

    @Column(name = "loss_amount", insertable = false, updatable = false, nullable = false, precision = 15, scale = 2)
    private BigDecimal lossAmount;

    @Column(name = "asset_account_id", insertable = false, updatable = false, nullable = false)
    private Long assetAccountId;

    @Column(name = "fund_account_id", insertable = false, updatable = false, nullable = false)
    private Long fundAccountId;

    @Column(name = "gain_account_id", insertable = false, updatable = false, nullable = false)
    private Long gainAccountId;

    @Column(name = "loss_account_id", insertable = false, updatable = false, nullable = false)
    private Long lossAccountId;

    @Column(name = "revenue_account_id", insertable = false, updatable = false, nullable = false)
    private Long revenueAccountId;

    @Column(name = "receivable_account_id", insertable = false, updatable = false, nullable = false)
    private Long receivableAccountId;

    @Column(name = "vat_account_id", insertable = false, updatable = false, nullable = false)
    private Long vatAccountId;

    @Column(name = "credit_note_type", insertable = false, updatable = false, nullable = false, length = 20)
    private String creditNoteType;

    @Column(name = "credit_note_id", insertable = false, updatable = false)
    private Long creditNoteId;

    @Column(name = "credit_note_entry_id", insertable = false, updatable = false)
    private Long creditNoteEntryId;

    @Column(name = "reversal_entry_id", insertable = false, updatable = false)
    private Long reversalEntryId;

    @Column(name = "reversal_date", insertable = false, updatable = false)
    private LocalDate reversalDate;

    @Column(name = "reversal_reason", insertable = false, updatable = false, length = 500)
    private String reversalReason;

    @Column(name = "active_asset_id", insertable = false, updatable = false)
    private Long activeAssetId;

    @Column(name = "created_at", insertable = false, updatable = false, nullable = false)
    private Instant createdAt;

    @Column(name = "reversed_at", insertable = false, updatable = false)
    private Instant reversedAt;

    public Long getId() { return id; }
    public Long getTenantId() { return tenantId; }
    public Long getCompanyId() { return companyId; }
    public Long getAssetId() { return assetId; }
    public String getOperationKey() { return operationKey; }
    public byte[] getRequestFingerprint() { return requestFingerprint == null ? null : requestFingerprint.clone(); }
    public LocalDate getSaleDate() { return saleDate; }
    public String getReason() { return reason; }
    public Long getInvoiceId() { return invoiceId; }
    public Long getInvoiceLineId() { return invoiceLineId; }
    public InvoiceOrigin getInvoiceOrigin() { return invoiceOrigin; }
    public Long getInvoiceEntryId() { return invoiceEntryId; }
    public Long getSaleEntryId() { return saleEntryId; }
    public String getCurrencyCode() { return currencyCode; }
    public BigDecimal getHistoricalCost() { return historicalCost; }
    public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
    public BigDecimal getCarryingAmount() { return carryingAmount; }
    public BigDecimal getProceedsNet() { return proceedsNet; }
    public BigDecimal getTaxPct() { return taxPct; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getInvoiceTotal() { return invoiceTotal; }
    public BigDecimal getGainAmount() { return gainAmount; }
    public BigDecimal getLossAmount() { return lossAmount; }
    public Long getAssetAccountId() { return assetAccountId; }
    public Long getFundAccountId() { return fundAccountId; }
    public Long getGainAccountId() { return gainAccountId; }
    public Long getLossAccountId() { return lossAccountId; }
    public Long getRevenueAccountId() { return revenueAccountId; }
    public Long getReceivableAccountId() { return receivableAccountId; }
    public Long getVatAccountId() { return vatAccountId; }
    public String getCreditNoteType() { return creditNoteType; }
    public Long getCreditNoteId() { return creditNoteId; }
    public Long getCreditNoteEntryId() { return creditNoteEntryId; }
    public Long getReversalEntryId() { return reversalEntryId; }
    public LocalDate getReversalDate() { return reversalDate; }
    public String getReversalReason() { return reversalReason; }
    public Long getActiveAssetId() { return activeAssetId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReversedAt() { return reversedAt; }
    public boolean isActive() { return reversalEntryId == null; }
}
