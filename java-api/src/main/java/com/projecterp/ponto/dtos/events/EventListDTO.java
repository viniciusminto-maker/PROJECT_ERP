package com.projecterp.ponto.dtos.events;

import java.util.List;

/** the event natures (for the screen) and the events that are not deleted, by code */
public record EventListDTO(List<EventNatureDTO> categories, List<EventItemDTO> items) {}
