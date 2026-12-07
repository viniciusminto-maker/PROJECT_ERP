package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Action;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Result;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

/*
 * A registration of Settings -> Spreadsheets: its columns, the export (what is registered, in the same columns) and the
 * import (creates what is new and changes what exists, by the key). A row with an error does not stop the others.
 */
@Slf4j
public abstract class Sheet {
    private final String key;
    private final String title;
    private final String group;
    private final String about;
    private final List<Column> columns;

    protected Sheet(String key, String title, String group, String about, List<Column> columns) {
        this.key = key;
        this.title = title;
        this.group = group;
        this.about = about;
        this.columns = List.copyOf(columns);
    }

    public String key() {
        return key;
    }

    public String title() {
        return title;
    }

    public String group() {
        return group;
    }

    public String about() {
        return about;
    }

    public List<Column> columns() {
        return columns;
    }

    protected Column column(int i) {
        return columns.get(i);
    }

    /** false: export only */
    public boolean imports() {
        return true;
    }

    /** only the master user sees it */
    public boolean masterOnly() {
        return false;
    }

    /** rows sharing the key form one record (the key may repeat in the file) */
    public boolean grouped() {
        return false;
    }

    /** the role the export needs (the read role of the registration) */
    public abstract String readRole();

    /** the role the import needs (the write role of the registration) */
    public String writeRole() {
        return readRole();
    }

    /** the rows of the export, one value per column (from the accessors of the response DTOs) */
    public abstract List<Line> export(Context x);

    /** the key of a row (to check and to show in the results) */
    public abstract String keyOf(Row r);

    /** the keys already registered, normalized (to say "create" or "update" before importing) */
    public abstract Set<String> existing(Context x);

    /** saves one row */
    protected abstract Saved save(Context x, Row r);

    /** saves every row; the sheets with several rows per record override it */
    public List<Result> saveAll(Context x, List<Row> rows) {
        List<Result> out = new ArrayList<>();
        for (Row r : rows) {
            try {
                Saved s = save(x, r);
                out.add(new Result(r.number(), keyOf(r), s.action(), s.message()));
            } catch (RuntimeException e) {
                out.add(new Result(r.number(), keyOf(r), Action.ERROR, message(e)));
            }
        }
        return out;
    }

    /** the message of a row that failed: the rule's own text, or a generic one (the detail goes to the log) */
    public static String message(RuntimeException e) {
        if (e instanceof ApiErrorException a) return a.getMessage();
        log.warn("spreadsheet row failed: {}", ExUtils.formatEx(e));
        return "Erro no servidor.";
    }
}
