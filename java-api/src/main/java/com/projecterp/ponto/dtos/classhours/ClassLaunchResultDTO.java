package com.projecterp.ponto.dtos.classhours;

/** classes launched, classes replaced (cleared days) and the message the screen shows */
public record ClassLaunchResultDTO(int launched, int replaced, String message) {}
