package com.projecterp.ponto.dtos.imports;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Body of the registration import. Old fields: origem -> origin, base -> tenant, simular -> simulate, servidor -> server,
 * parametro -> parameterCode, horario -> scheduleCode.
 *
 * @param origin Saturno database on the SQL Server
 * @param tenant target tenant (base) of the PROJECT_ERP
 * @param simulate does everything and rolls it back; anything but false simulates (as before)
 * @param server SQL Server (server, server\instance or server,port); empty = SATURNO_SERVER
 * @param parameterCode code of the default parameter of the imported employees
 * @param scheduleCode code of the schedule of employees whose schedule did not come
 */
public record RegistrationImportDTO(
        @NotNull(message = "Escolha o banco do Saturno (origem).")
                @Pattern(regexp = "^[A-Za-z0-9_\\-]{1,100}$", message = "Escolha o banco do Saturno (origem).")
                String origin,
        String tenant,
        Boolean simulate,
        @Pattern(regexp = "^\\s*([A-Za-z0-9_.\\-\\\\,]{1,120})?\\s*$", message = "Nome de servidor inválido.")
                String server,
        Integer parameterCode,
        Integer scheduleCode) {

    /** only an explicit false writes for real */
    public boolean simulateOrDefault() {
        return !Boolean.FALSE.equals(simulate);
    }

    public String serverOrEmpty() {
        return server == null ? "" : server.trim();
    }
}
