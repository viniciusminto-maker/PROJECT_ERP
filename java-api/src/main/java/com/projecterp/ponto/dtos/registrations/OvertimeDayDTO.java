package com.projecterp.ponto.dtos.registrations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * a week entry of an overtime table: weekday 0..10, its name, up to 4 overtime bands (null = empty band) and the
 * standby, meal and art. 71 events
 */
public record OvertimeDayDTO(
        Integer weekday,
        String name,
        @Valid @Size(max = 4, message = "Faixas de hora extra demais.") List<OvertimeBandDTO> overtime,
        EventRefDTO standby,
        EventRefDTO meal,
        EventRefDTO art71) {}
