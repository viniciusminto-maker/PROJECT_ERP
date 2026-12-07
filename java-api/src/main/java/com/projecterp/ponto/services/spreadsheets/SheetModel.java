package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * The pieces every sheet uses: a column, a row read from the file, a row to export, the result of a row and the import
 * context.
 */
public final class SheetModel {
    private SheetModel() {}

    /** a column of the sheet: the title in the file (PT-BR), the field it fills, whether it is required, help, example */
    public record Column(String title, String field, boolean required, String help, String example) {
        public static Column optional(String title, String field, String help, String example) {
            return new Column(title, field, false, help, example);
        }

        public static Column required(String title, String field, String help, String example) {
            return new Column(title, field, true, help, example);
        }
    }

    /** a filled row of the file: its number in Excel and field -> text (only the filled ones) */
    public record Row(int number, Map<String, String> values) {
        public String text(String field) {
            String v = values.get(field);
            return v == null ? "" : v;
        }

        public boolean has(String field) {
            return !text(field).isEmpty();
        }

        /** the text of a column of the sheet ("" when empty) */
        public String text(Column c) {
            return text(c.field());
        }

        public boolean has(Column c) {
            return has(c.field());
        }

        /** the text of the column when filled; else the value registered (a change keeps what the row leaves empty) */
        public String textOr(Column c, String current) {
            return has(c) ? text(c) : current;
        }
    }

    /**
     * A row to export: column -> value, written as text (a Double as a code: 101.0 -> "101"; null or "" leaves the cell
     * empty). The sheet fills it from the accessors of the response DTO.
     */
    public static final class Line {
        private final Map<String, Object> values = new LinkedHashMap<>();

        public Line set(Column c, Object value) {
            values.put(c.field(), value);
            return this;
        }

        public Object get(Column c) {
            return values.get(c.field());
        }
    }

    /** what happened to a row: created, updated, unchanged (with the reason) or error (with the message) */
    public enum Action {
        CREATE,
        UPDATE,
        CREATED,
        UPDATED,
        UNCHANGED,
        ERROR;

        public String value() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** the result of a row; message: the reason (unchanged), the detail (updated) or the error, in PT-BR */
    public record Result(int row, String key, Action action, String message) {
        public static Result created(Row r, String key) {
            return new Result(r.number(), key, Action.CREATED, null);
        }

        public static Result updated(Row r, String key) {
            return new Result(r.number(), key, Action.UPDATED, null);
        }
    }

    /** what saving one row did (the sheets answer this) */
    public record Saved(Action action, String message) {
        public static final Saved CREATED = new Saved(Action.CREATED, null);
        public static final Saved UPDATED = new Saved(Action.UPDATED, null);

        public static Saved unchanged(String reason) {
            return new Saved(Action.UNCHANGED, reason);
        }

        public static Saved updated(String detail) {
            return new Saved(Action.UPDATED, detail);
        }
    }

    /** a value of the file that cannot be used: the message goes to the row (or to the whole file) */
    public static final class SheetException extends InvalidRequestException {
        public SheetException(String message) {
            super(message, "INVALID_SPREADSHEET");
        }
    }

    /**
     * A list kept in the context, with the type of what it holds: memo(key, read) only accepts a reader of that type, so
     * the value read back is always of the type of its key.
     */
    public static final class Key<T> {
        private final String name;

        private Key(String name) {
            this.name = name;
        }

        public static <T> Key<T> of(String name) {
            return new Key<>(name);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key<?> k && k.name.equals(name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name);
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** one export or import: who asks and the lists already read (to find ids by code without reading twice) */
    public static final class Context {
        private final CredentialsDTO who;
        private final Map<Key<?>, Object> cache = new HashMap<>();

        public Context(CredentialsDTO who) {
            this.who = who;
        }

        public CredentialsDTO who() {
            return who;
        }

        public <T> T memo(Key<T> key, Supplier<T> read) {
            if (!cache.containsKey(key)) cache.put(key, read.get()); // read may use memo itself
            @SuppressWarnings("unchecked") // only memo puts in the cache, always a T under a Key<T>
            T value = (T) cache.get(key);
            return value;
        }

        /** a list changed (a row created a record): it is read again when needed */
        public void forget(Key<?> key) {
            cache.remove(key);
        }
    }
}
