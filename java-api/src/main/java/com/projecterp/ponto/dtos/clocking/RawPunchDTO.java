package com.projecterp.ponto.dtos.clocking;

import java.time.LocalDateTime;

/*
 * The raw punch written (hs_tb_01311). Old fields (the table columns): pk_id_tb_01311, nm_nsr_tb_01311,
 * nm_ser_tb_01311, nm_pis_tb_01311, cpf, dt_marc_tb_01311, ds_fabr_tb_01311, ds_mode_tb_01311, dt_grav_tb_01311,
 * dt_status_import.
 */
public record RawPunchDTO(
        Integer id,
        String nsr,
        String serial,
        Long pis,
        String cpf,
        LocalDateTime punchTime,
        String manufacturer,
        String model,
        LocalDateTime recordedAt,
        Boolean imported) {}
