package com.projecterp.ponto.dtos.credential;

import java.util.List;

/**
 * The employee credential the app sends in X-Colaborador on the routes of one employee.
 *
 * @param expiresAt epoch milliseconds
 * @param employeeIds the links (pk) the credential covers
 */
public record CredentialDTO(String credential, long expiresAt, List<Long> employeeIds) {}
