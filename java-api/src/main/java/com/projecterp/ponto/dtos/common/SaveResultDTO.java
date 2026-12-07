package com.projecterp.ponto.dtos.common;

/**
 * a record saved: its id and the message the screen shows. The id is always written (null included); the answers that
 * leave a null id out (classhours/ClassHourResultDTO, events/EventResultDTO) keep their own record.
 */
public record SaveResultDTO(Integer id, String message) {}
