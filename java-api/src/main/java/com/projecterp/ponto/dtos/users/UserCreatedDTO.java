package com.projecterp.ponto.dtos.users;

/** the new user; password is the generated one (null when it was typed) */
public record UserCreatedDTO(Integer id, String login, String password, boolean typed, int companyCount) {}
