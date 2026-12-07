package com.projecterp.ponto.dtos.solicitations;

import java.util.List;

/** The HR queue. Old fields: pendentes -> pending (count in the caller's companies), items. */
public record SolicitationListDTO(long pending, List<SolicitationDTO> items) {}
