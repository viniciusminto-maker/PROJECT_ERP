package com.projecterp.ponto.dtos.locations;

import java.util.List;

/** the period used (aaaa-mm-dd) and up to 1000 employees, the ones with punches outside the fence first */
public record LocationEmployeesDTO(String from, String until, List<LocationEmployeeDTO> items) {}
