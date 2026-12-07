package com.projecterp.ponto.dtos.users;

/** the generated temporary password (null when it was typed: the API never returns a typed password) */
public record NewPasswordDTO(String password, boolean typed) {}
