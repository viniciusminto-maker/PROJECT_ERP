package com.projecterp.ponto.dtos.registrations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * an overtime table (hs_tb_01190 + hs_tb_01191) with its 11 week entries (Sunday..Saturday, holiday, day off, rest,
 * compensated). type: D (day) or N (night).
 */
public record OvertimeTableDTO(
        Integer id,
        Integer code,
        @Size(max = 500, message = "Descrição da tabela grande demais.") String description,
        String type,
        Boolean distinguishesRest,
        Boolean distinguishesCompensated,
        Boolean concatenatesNight,
        Boolean distinguishesMealStandby,
        @Valid @Size(max = 20, message = "Semana da tabela grande demais.") List<OvertimeDayDTO> week) {}
