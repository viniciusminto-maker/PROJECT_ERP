package com.projecterp.ponto.dtos.persons;

import jakarta.validation.constraints.Size;

/** create/rename a justification (stored in upper case with up to 100 characters; at least 3) */
public record JustificationSaveDTO(@Size(max = 1000, message = "Descrição grande demais.") String description) {}
