package com.projecterp.ponto.dtos.locations;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** the fences of the employee after a write and, when there is one, the message the screen shows */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FencesResultDTO(List<FenceDTO> fences, String message) {}
