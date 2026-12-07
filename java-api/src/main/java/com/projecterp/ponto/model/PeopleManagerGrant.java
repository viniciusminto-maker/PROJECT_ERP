package com.projecterp.ponto.model;

import java.util.List;

/**
 * Grant of the face registration through the app (PE-13): HR's (site login + password) or the PEOPLE MANAGER's (face
 * checked by the server). {@code manager} is the manager employee (null = HR grant); {@code companies} empty or null =
 * every company.
 */
public record PeopleManagerGrant(
        String login,
        String tenant,
        List<Integer> companies,
        Long manager,
        boolean withinDeadline,
        boolean activeUser) {

    public boolean ofManager() {
        return manager != null && manager > 0;
    }

    /** does the grant reach an employee of this company? */
    public boolean covers(Integer company) {
        if (companies == null || companies.isEmpty()) return true;
        return company != null && companies.contains(company);
    }
}
