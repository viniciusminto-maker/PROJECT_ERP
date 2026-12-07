package com.projecterp.ponto.services.maintenance;

import java.util.List;

/*
 * What the general maintenance can change, with the Saturno option codes (kept in hs_tb_01600.cd_opcao, so they do not
 * change). type says how the value is read; list is the lookup list (GET /api/lookups) the screen offers for a reference.
 * The column each option changes is in the DAO (dao/maintenance/MaintenanceDAO).
 */
final class MaintenanceOptions {
    private MaintenanceOptions() {}

    static final String REFERENCE = "reference";
    static final String WORKDAY = "workday";
    static final String CATEGORY = "category";
    static final String MINUTES = "minutes";
    static final String PERCENT = "percent";
    static final String AMOUNT = "amount";
    static final String BOOLEAN = "boolean";
    static final String FACE = "face";
    static final String SITUATION = "situation";

    static final int SCHEDULE_FROM_DATE = 9;
    static final int COMPANY = 0;
    static final int DISMISSAL = 26;
    static final int LEAVE = 27;

    /** the employee categories of the Saturno, by code 0-3 */
    static final List<String> CATEGORIES = List.of("Mensalista", "Horista", "Estagiário", "Professor");

    record Option(int code, String name, String type, String list) {}

    static final List<Option> ALL = List.of(
            new Option(COMPANY, "Empresa", REFERENCE, "companies"),
            new Option(1, "Cargo", REFERENCE, "jobTitles"),
            new Option(2, "Departamento", REFERENCE, "departments"),
            new Option(3, "Centro de custo", REFERENCE, "costCenters"),
            new Option(4, "Parâmetro de cálculo", REFERENCE, "parameters"),
            new Option(5, "Calendário", REFERENCE, "calendars"),
            new Option(6, "Tolerância de atrasos", REFERENCE, "lateTolerances"),
            new Option(7, "Tolerância de horas extras", REFERENCE, "overtimeTolerances"),
            new Option(8, "Controle de localização", REFERENCE, "locations"),
            new Option(SCHEDULE_FROM_DATE, "Horário (a partir de uma data)", WORKDAY, "schedules"),
            new Option(10, "Escala (a partir de uma data)", WORKDAY, "rosters"),
            new Option(11, "Tipo de colaborador (mensalista, horista, estagiário, professor)", CATEGORY, null),
            new Option(12, "Base de horas mensal", MINUTES, null),
            new Option(13, "Salário: reajuste em %", PERCENT, null),
            new Option(14, "Salário: somar valor (R$)", AMOUNT, null),
            new Option(15, "Horas in itinere (habilita)", MINUTES, null),
            new Option(16, "Isento de marcação", BOOLEAN, null),
            new Option(17, "Considera feriado como dia normal", BOOLEAN, null),
            new Option(18, "Aponta hora extra na refeição", BOOLEAN, null),
            new Option(19, "Gera marcação pré-assinalada na refeição", BOOLEAN, null),
            new Option(20, "Horário alternativo 1", REFERENCE, "schedules"),
            new Option(21, "Horário alternativo 2", REFERENCE, "schedules"),
            new Option(22, "Horário alternativo 3", REFERENCE, "schedules"),
            new Option(25, "Reconhecimento facial", FACE, null),
            new Option(DISMISSAL, "Desligamento", SITUATION, null),
            new Option(LEAVE, "Férias / afastamento / aviso prévio / maternidade", SITUATION, null));

    static Option of(Integer code) {
        if (code == null) return null;
        for (Option o : ALL) if (o.code() == code) return o;
        return null;
    }
}
