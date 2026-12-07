package com.projecterp.ponto.services.spreadsheets.sheets;

import com.projecterp.ponto.dtos.ai.AiDTO;
import com.projecterp.ponto.services.ai.AiAuditService;
import java.util.List;

/** The value rules of the sheets (package-private) for the write parity test. */
public final class EventsSheetAccess {
    private EventsSheetAccess() {}

    public static Double factor(String text) {
        return EventsSheet.factor(text);
    }

    public static Double percent(Double v, double fallback) {
        return ParametersSheet.orDefault(v, fallback);
    }

    public static double quantity(Double q) {
        return PpeProfilesSheet.quantity(q);
    }

    public static List<AiDTO.Action> storedActions(List<AiDTO.Action> actions) {
        return AiAuditService.storedActions(actions);
    }
}
