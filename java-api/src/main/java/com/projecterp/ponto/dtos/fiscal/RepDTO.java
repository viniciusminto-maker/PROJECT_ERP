package com.projecterp.ponto.dtos.fiscal;

/*
 * A REP (series) of the tenant for the fiscal files screen (old items[] of GET /api/fiscal/reps).
 * type: repp (REP-P of an establishment), repc (physical REP-C), rep1510 (Portaria 1510 clock), legacy (old web/app
 * series, old "antigo"). REP-P items carry companyId/name/records; clock items carry manufacturer/model/typeConfirmed.
 */
public record RepDTO(
        String serial,
        String type,
        Integer companyId,
        String name,
        String manufacturer,
        String model,
        long punches,
        Long records,
        long nsr,
        String first,
        String last,
        Boolean typeConfirmed) {}
