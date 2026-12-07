package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** a movement and its items */
public record MovementDetailDTO(MovementDTO movement, List<MovementItemDTO> items) {}
