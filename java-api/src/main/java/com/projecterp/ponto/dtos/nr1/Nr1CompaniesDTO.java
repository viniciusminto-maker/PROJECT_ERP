package com.projecterp.ponto.dtos.nr1;

import java.util.List;

/** the companies of the session's tenant with their NR-1 key; canChange = the caller is the master user */
public record Nr1CompaniesDTO(boolean canChange, List<Nr1CompanyDTO> items) {}
