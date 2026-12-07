package com.projecterp.ponto.services.registrations;

import com.projecterp.ponto.dao.registrations.RegistrationEventsDAO;
import com.projecterp.ponto.dao.registrations.RegistrationLookupsDAO;
import com.projecterp.ponto.dtos.common.CityDTO;
import com.projecterp.ponto.dtos.registrations.EventDTO;
import com.projecterp.ponto.dtos.registrations.FileDTO;
import com.projecterp.ponto.enums.RegistrationType;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Lookups of the registrations screens: the active events of the event fields, the cities of the company form and the
 * "who uses" spreadsheet (CSV that opens in Excel: ";" and UTF-8 with BOM) with payroll, name and CPF of the ACTIVE
 * employees that use a company, schedule, roster or parameter, in the caller's companies only.
 */
@Service
@RequiredArgsConstructor
public class RegistrationLookupsService {
    private final RegistrationLookupsDAO lookups;
    private final RegistrationEventsDAO events;

    @Transactional(readOnly = true)
    public List<EventDTO> events() {
        return events.events(true).stream()
                .map(e -> new EventDTO(e.id(), e.code(), e.description(), e.factor()))
                .toList();
    }

    /** cities of the state (2 letters, empty = all) whose name starts with the text */
    @Transactional(readOnly = true)
    public List<CityDTO> cities(String state, String nameStart) {
        String uf = state == null ? "" : state.trim().toUpperCase(Locale.ROOT);
        if (uf.length() > 2) uf = uf.substring(0, 2);
        return lookups.cities(uf, nameStart == null ? "" : nameStart.trim());
    }

    /** the CSV of the active employees that use the registration */
    @Transactional(readOnly = true)
    public FileDTO usedBy(String typeKey, int id, CredentialsDTO who) {
        RegistrationType type = RegistrationType.fromKey(typeKey)
                .orElseThrow(() -> new NotFoundException("Tipo de cadastro não encontrado."));
        List<RegistrationLookupsDAO.UsedByRow> rows = lookups.usedBy(type, id, who.companyIds());
        String label = type.label().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder("﻿");
        sb.append(String.join(";", "Código " + label, "Descrição " + label, "Folha", "Nome", "CPF", "Empresa"));
        for (RegistrationLookupsDAO.UsedByRow r : rows) {
            String cpf = r.cpfDigits() == null ? "" : r.cpfDigits();
            sb.append("\r\n")
                    .append(String.join(
                            ";",
                            cell(r.code() == null ? "" : String.valueOf(r.code())),
                            cell(r.description()),
                            cell(r.payroll() == null ? "" : r.payroll().trim()),
                            cell(r.name()),
                            cell(RegistrationRules.formatCpf(cpf)),
                            cell(r.company())));
        }
        return new FileDTO(
                "colaboradores_" + type.key() + "_" + id + ".csv",
                "text/csv; charset=utf-8",
                sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** a CSV cell: quoted when it has ; " or a line break */
    static String cell(String value) {
        String s = value == null ? "" : value;
        return s.matches("(?s).*[;\"\\r\\n].*") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }
}
