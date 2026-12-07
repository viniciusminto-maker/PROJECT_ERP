package com.projecterp.ponto.dtos.timesheet;

/** Body of disregard/restore/delete. Old field: justificativa -> justificationId (reason kept on a disregarded punch). */
public record PunchActionDTO(Integer justificationId) {}
