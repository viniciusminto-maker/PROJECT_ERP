package com.projecterp.ponto.dtos.personsextra;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * create/update of a roster: code, description (kept with up to 80 characters), first day of the cycle "yyyy-mm-dd",
 * base hours, the options and the WHOLE day sequence (2 to 60 days, replaces the current one)
 */
public record RosterSaveDTO(
        Integer code,
        @Size(max = 500, message = "Descrição grande demais.") String description,
        @Size(max = 10, message = "Data inválida.") String start,
        Integer baseHours,
        Boolean dsr,
        Boolean restDayOff,
        Boolean nightShiftBonus,
        Boolean holidayAsNormalDay,
        Boolean sundayAsNormalDay,
        Boolean absenceOnHoliday,
        Boolean vacationAsNormalDay,
        Boolean compensatedBridge,
        @Valid @Size(max = 1000, message = "A sequência pode ter no máximo 60 dias.") List<RosterDayInputDTO> days) {

    public List<RosterDayInputDTO> daysOrEmpty() {
        return days == null ? List.of() : days;
    }
}
