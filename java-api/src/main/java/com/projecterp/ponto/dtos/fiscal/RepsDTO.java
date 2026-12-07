package com.projecterp.ponto.dtos.fiscal;

import java.util.List;

/** GET /api/fiscal/reps (old { ok, items, config }). */
public record RepsDTO(List<RepDTO> items, FiscalConfigDTO config) {}
