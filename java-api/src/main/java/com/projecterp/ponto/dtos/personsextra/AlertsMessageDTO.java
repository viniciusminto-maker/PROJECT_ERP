package com.projecterp.ponto.dtos.personsextra;

import java.util.List;

/** a change done: the message to show and the alerts (adjustments, closed period...) */
public record AlertsMessageDTO(List<String> alerts, String message) {}
