package com.projecterp.ponto.dtos.documents;

import jakarta.validation.constraints.Size;

/** delete for good: the title the screen shows goes only to the change log */
public record DocumentDeleteDTO(@Size(max = 1000, message = "Título grande demais.") String title) {}
