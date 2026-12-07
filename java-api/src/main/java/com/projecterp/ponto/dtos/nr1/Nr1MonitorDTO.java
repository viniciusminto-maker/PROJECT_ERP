package com.projecterp.ponto.dtos.nr1;

import java.util.List;

/**
 * the NR-1 monitor (master only): period, window, the notice, the ruler and its bands, the team summary, the daily team
 * series and the people (the ones that need a look first on top)
 */
public record Nr1MonitorDTO(
        String from,
        String to,
        Nr1WindowDTO window,
        String warning,
        Nr1ParametersDTO parameters,
        List<Nr1BandDTO> bands,
        Nr1SummaryDTO summary,
        List<Nr1SeriesDayDTO> series,
        List<Nr1PersonDTO> items) {}
