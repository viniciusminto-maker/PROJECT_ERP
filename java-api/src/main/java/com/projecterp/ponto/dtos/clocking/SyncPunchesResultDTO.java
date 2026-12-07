package com.projecterp.ponto.dtos.clocking;

import com.projecterp.ponto.dtos.fiscal.ReceiptDataDTO;
import java.util.List;
import java.util.Map;

/*
 * Answer of POST /api/sync/punches (old ok, aceitos, duplicados, rejeitados, comprovantes), keyed by the localId of the
 * app: accepted -> NSR, rejected -> reason (PT-BR), receipts -> receipt items of the REP-P punch.
 */
public record SyncPunchesResultDTO(
        Map<String, String> accepted,
        List<String> duplicates,
        Map<String, String> rejected,
        Map<String, ReceiptDataDTO> receipts) {}
