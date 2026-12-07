package com.projecterp.ponto.dtos.clocking;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** POST /api/sync/punches (old pontos[]): the punches of the app's offline queue. */
public record SyncPunchesDTO(@Valid @Size(max = 5000, message = "Batidas demais.") List<AppPunch> punches) {

    /*
     * A punch of the queue. Old fields: idLocal, pk, dtMarc, rosto, offline, geo{lat, lng, precisao}.
     *
     * @param punchTime time of the punch on the phone (ISO, with or without offset); null = now
     * @param offline sent from the offline queue; null = decided by the age of the punch (3 min)
     */
    public record AppPunch(
            @Size(max = 100, message = "Identificador local inválido.") String localId,
            Integer employeeId,
            @Size(max = 40, message = "Hora da batida inválida.") String punchTime,
            JsonNode face,
            Boolean offline,
            Geo geo) {}

    /** GPS of the punch (old precisao -> accuracy) */
    public record Geo(Double lat, Double lng, Double accuracy) {}
}
