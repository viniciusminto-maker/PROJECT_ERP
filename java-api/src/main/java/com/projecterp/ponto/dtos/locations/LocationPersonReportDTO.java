package com.projecterp.ponto.dtos.locations;

import java.util.List;

/** where an employee punched and signed in the period, evaluated against the active fences */
public record LocationPersonReportDTO(
        String from,
        String until,
        LocationPersonDTO person,
        List<FenceDTO> fences,
        FenceDTO fence,
        List<LocationPointDTO> points,
        List<LocationSignatureDTO> signatures) {}
