package com.projecterp.ponto.dtos.imports;

import java.util.List;

/**
 * Parameters and schedules of the target tenant, to choose the defaults of the import. Old fields: parametros ->
 * parameters, horarios -> schedules; codigo -> code, descricao -> description.
 */
public record ImportDefaultsDTO(List<Option> parameters, List<Option> schedules) {
    public record Option(Integer code, String description) {}
}
