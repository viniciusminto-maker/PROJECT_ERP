package com.projecterp.ponto.services.spreadsheets.sheets;

import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import java.util.List;
import java.util.Set;

/** A registration that is only exported (it is created elsewhere): importing it is refused. */
abstract class ExportOnlySheet extends Sheet {
    ExportOnlySheet(String key, String title, String group, String about, List<Column> columns) {
        super(key, title, group, about, columns);
    }

    @Override
    public final boolean imports() {
        return false;
    }

    @Override
    public Set<String> existing(Context x) {
        return Set.of();
    }

    @Override
    protected final Saved save(Context x, Row r) {
        throw new SheetException("Este cadastro é só para exportar.");
    }
}
