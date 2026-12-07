package com.projecterp.ponto.exceptions;

import java.sql.SQLException;
import java.util.regex.Pattern;

/** Exception text for the LOG only (class, first lines, two stack frames; database row values masked). Never for the client. */
public final class ExUtils {
    private ExUtils() {}

    private static final String DATABASE_DETAIL_OMITTED = " [database detail omitted]";
    // A SQL literal between single quotes ('' is an escaped quote) can hold a row value, e.g. a CPF.
    // Possessive form: no recursion per character, so a very long literal cannot overflow the stack.
    private static final Pattern SQL_LITERAL = Pattern.compile("'[^']*+(?:''[^']*+)*+'");

    public static String formatEx(Exception ex) {
        if (ex == null) {
            return "Exception is null";
        }

        // A database error keeps only the first line of each message: the PostgreSQL driver writes the
        // Detail (row values, e.g. a CPF) on the following lines, under a label translated by locale.
        boolean databaseError = hasSqlException(ex);

        StringBuilder formatted = new StringBuilder();

        formatted.append("Exception: ").append(ex.getClass().getName());
        if (ex.getMessage() != null) {
            formatted.append(" | Message: ").append(message(ex, databaseError));
        }

        String sqlState = databaseError ? findSqlState(ex) : null;
        if (sqlState != null) {
            formatted.append(" | SQLState: ").append(sqlState);
        }

        formatted.append(" | Stack Trace: ");
        StackTraceElement[] stackTrace = ex.getStackTrace();
        int stackTraceLimit = Math.min(2, stackTrace.length); // Limit to 2 elements
        for (int i = 0; i < stackTraceLimit; i++) {
            if (i > 0) {
                formatted.append("; ");
            }
            formatted.append(stackTrace[i].toString());
        }
        if (stackTrace.length > 2) {
            formatted.append("; ... (").append(stackTrace.length - 2).append(" more elements)");
        }

        Throwable cause = ex.getCause();
        if (cause != null) {
            formatted.append(" | Caused by: ").append(cause.getClass().getName());
            if (cause.getMessage() != null) {
                formatted.append(" | Cause Message: ").append(message(cause, databaseError));
            }
            StackTraceElement[] causeStackTrace = cause.getStackTrace();
            formatted.append(" | Cause Stack Trace: ");
            int causeStackTraceLimit = Math.min(2, causeStackTrace.length); // Limit to 2 elements
            for (int i = 0; i < causeStackTraceLimit; i++) {
                if (i > 0) {
                    formatted.append("; ");
                }
                formatted.append(causeStackTrace[i].toString());
            }
            if (causeStackTrace.length > 2) {
                formatted.append("; ... (").append(causeStackTrace.length - 2).append(" more elements)");
            }
        }

        return formatted.toString();
    }

    private static String message(Throwable throwable, boolean databaseError) {
        String message = throwable.getMessage();
        if (!databaseError) {
            return message;
        }
        // Literals first: one may hold a line break, and the cut below would leave its start in the log.
        message = SQL_LITERAL.matcher(message).replaceAll("'?'");
        int lineBreak = message.indexOf('\n');
        if (lineBreak >= 0) {
            message = message.substring(0, lineBreak).stripTrailing() + DATABASE_DETAIL_OMITTED;
        }
        return message;
    }

    private static boolean hasSqlException(Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (current instanceof SQLException) {
                return true;
            }
        }
        return false;
    }

    public static String findSqlState(Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (current instanceof SQLException sqlException && sqlException.getSQLState() != null) {
                return sqlException.getSQLState();
            }
        }
        return null;
    }
}
