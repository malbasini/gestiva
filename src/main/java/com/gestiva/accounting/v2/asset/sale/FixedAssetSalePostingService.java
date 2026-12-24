package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePreparationService.Prepared;
import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePreparationService.Replay;
import com.gestiva.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Only the dedicated sale workflow may call this coordinator. Not a generic invoice endpoint. */
@Service
public class FixedAssetSalePostingService {
    private final FixedAssetSalePreparationService preparation;
    private final FixedAssetSalePostingWriter writer;

    public record Result(long saleId, boolean replayed) {
        public Result {
            if (saleId <= 0) throw new IllegalStateException("Identificativo cessione non valido.");
        }
    }

    public FixedAssetSalePostingService(FixedAssetSalePreparationService preparation,
                                        FixedAssetSalePostingWriter writer) {
        this.preparation = preparation;
        this.writer = writer;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Result post(FixedAssetSaleRequest request) {
        if (request == null) throw new BusinessException("Dati cessione obbligatori.");
        // Preflight itself requires the same writable transaction and holds the asset/company locks.
        var outcome = preparation.prepare(request);
        return switch (outcome) {
            case Replay replay -> new Result(replay.saleId(), true);
            case Prepared prepared -> new Result(writer.post(prepared), false);
        };
    }
}
