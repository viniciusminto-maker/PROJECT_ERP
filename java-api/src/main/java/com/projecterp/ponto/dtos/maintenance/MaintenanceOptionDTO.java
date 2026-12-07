package com.projecterp.ponto.dtos.maintenance;

/** an option (Saturno code): type reference, workday, category, minutes, boolean, face, percent, amount or situation; list = the lookup list the screen offers (reference and workday options) */
public record MaintenanceOptionDTO(int code, String name, String type, String list) {}
