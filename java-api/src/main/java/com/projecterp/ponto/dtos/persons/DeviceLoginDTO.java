package com.projecterp.ponto.dtos.persons;

/** a login the device may accept offline (only the login: no password verifier goes to the device) */
public record DeviceLoginDTO(String login) {}
