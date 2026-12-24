package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixedAssetSaleReversalService {
    private final FixedAssetSaleReversalPreparationService preparation;
    private final FixedAssetSaleReversalWriter writer;
    public FixedAssetSaleReversalService(FixedAssetSaleReversalPreparationService preparation,FixedAssetSaleReversalWriter writer) {
        this.preparation=preparation;this.writer=writer;
    }
    public record Result(long saleId,long creditNoteId,long creditNoteEntryId,long reversalEntryId,boolean replayed) {
        public Result {
            if(saleId<=0 || creditNoteId<=0 || creditNoteEntryId<=0 || reversalEntryId<=0 || creditNoteEntryId==reversalEntryId)
                throw new IllegalStateException("Riferimenti storno non validi.");
        }
    }
    @Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
    public Result reverse(FixedAssetSaleReversalRequest request) {
        if(request==null)throw new BusinessException("Dati storno obbligatori.");
        return switch(preparation.prepare(request)) {
            case FixedAssetSaleReversalPreparationService.Replay r -> new Result(r.saleId(),r.creditNoteId(),r.creditEntryId(),r.reversalEntryId(),true);
            case FixedAssetSaleReversalPreparationService.Prepared p -> writer.post(p);
        };
    }
}
