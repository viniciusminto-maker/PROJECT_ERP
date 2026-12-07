package com.projecterp.ponto.enums;

/*
 * The event fields of a calculation parameter (tab "Eventos" of Registrations -> Parameters, hs_tb_01120). key = the
 * name in the JSON contract; legacyKey = the name the screen messages carry ("Aba Eventos – <legacyKey>"); label = the
 * caption of the required ones (null = optional). The column of each one is in dao/registrations/ParametersDAO.
 */
public enum ParameterEvent {
    NORMAL_HOURS("normalHours", "horasNormais", "Horas normais"),
    NIGHT_NORMAL_HOURS("nightNormalHours", "horasNormaisNoturnas", null),
    ABSENCES("absences", "faltas", "Horas faltas"),
    MEAL_LATENESS("mealLateness", "atrasoRefeicao", null),
    LATENESS("lateness", "atrasos", "Horas atrasos"),
    EARLY_LEAVE("earlyLeave", "saidaAntecipada", null),
    NIGHT_PREMIUM("nightPremium", "adicionalNoturno", "Adicional noturno"),
    WEEKLY_REST("weeklyRest", "dsr", "Horas D.S.R"),
    WEEKLY_REST_DEDUCTED("weeklyRestDeducted", "dsrDescontado", "Horas D.S.R descontado"),
    COMPENSATION_COMPLEMENT("compensationComplement", "complementoCompensacao", null),
    COMPENSATION_CREDIT("compensationCredit", "creditoCompensacao", null),
    COMPENSATION_DEBIT("compensationDebit", "debitoCompensacao", null),
    ABSENCE_COMPLEMENT("absenceComplement", "complementoFalta", null),
    CREDIT_HOURS("creditHours", "horasCredoras", null),
    NIGHT_CREDIT_HOURS("nightCreditHours", "horasCredorasNoturnas", null),
    DEBIT_HOURS("debitHours", "horasDevedoras", null),
    VACATION("vacation", "ferias", null),
    LEAVE("leave", "afastamento", null),
    NOTICE_PERIOD("noticePeriod", "avisoPrevio", null),
    MATERNITY("maternity", "maternidade", null),
    REST_11H("rest11h", "intervalo11h", null),
    IN_ITINERE("inItinere", "inItinere", null),
    STANDBY("standby", "sobreaviso", null),
    WEEKLY_REST_REFLEX("weeklyRestReflex", "reflexoDsr", null),
    REST_35H("rest35h", "intervalo35h", null),
    MEAL_COMPLEMENT("mealComplement", "complementoRefeicao", null);

    private final String key;
    private final String legacyKey;
    private final String requiredLabel;

    ParameterEvent(String key, String legacyKey, String requiredLabel) {
        this.key = key;
        this.legacyKey = legacyKey;
        this.requiredLabel = requiredLabel;
    }

    public String key() {
        return key;
    }

    public String legacyKey() {
        return legacyKey;
    }

    /** caption of a required event; null = optional */
    public String requiredLabel() {
        return requiredLabel;
    }
}
