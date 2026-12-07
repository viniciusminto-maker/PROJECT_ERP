package com.projecterp.ponto.dtos.timesheet;

/*
 * Answer of a timesheet change. Old fields: mensagem -> message, recalculado -> recalculated (null when the change does
 * not recalculate), aviso -> warning (engine not migrated, future day).
 */
public record TimesheetResultDTO(String message, Boolean recalculated, String warning) {

    /** the outcome of a recalculation, before the message is known */
    public record Recalculation(Boolean recalculated, String warning) {
        public static final Recalculation DONE = new Recalculation(true, null);
        public static final Recalculation NOT_DONE = new Recalculation(false, null);
        public static final Recalculation NONE = new Recalculation(null, null);

        public TimesheetResultDTO with(String message) {
            return new TimesheetResultDTO(message, recalculated, warning);
        }
    }
}
