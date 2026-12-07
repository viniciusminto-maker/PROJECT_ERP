package com.projecterp.ponto.dtos.peoplemanager;

import java.time.LocalDateTime;

/** the 7-day grant of the people manager on this device, when it expires and the manager's name */
public record ManagerGrantDTO(String grant, LocalDateTime expiresAt, String name) {}
