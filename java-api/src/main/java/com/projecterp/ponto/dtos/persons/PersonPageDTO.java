package com.projecterp.ponto.dtos.persons;

import java.util.List;

/** a page of the person list */
public record PersonPageDTO(int page, int pageSize, int total, int pages, List<PersonListItemDTO> items) {}
