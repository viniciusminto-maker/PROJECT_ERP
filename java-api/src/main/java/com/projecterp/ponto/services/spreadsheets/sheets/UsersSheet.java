package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;

import com.projecterp.ponto.dtos.persons.LookupItemDTO;
import com.projecterp.ponto.dtos.users.UserDTO;
import com.projecterp.ponto.services.spreadsheets.SheetLists;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Users of the system: export only (master), only the users of this tenant; users are created on the screen, which shows
 * the initial password only once.
 */
public final class UsersSheet extends ExportOnlySheet {
    private static final Column LOGIN = optional("Login", "login", "", "");
    private static final Column TENANT = optional("Base", "tenant", "", "");
    private static final Column MASTER = optional("Master", "master", "", "");
    private static final Column ACTIVE = optional("Ativo", "active", "", "");
    private static final Column COMPANIES = optional("Empresas liberadas (códigos)", "companies", "vazio = todas", "");
    private static final Column CREATED_AT = optional("Criado em", "createdAt", "", "");
    private static final Column LAST_LOGIN_AT = optional("Último acesso", "lastLoginAt", "", "");

    private final SheetServices s;

    public UsersSheet(SheetServices s) {
        super(
                "users",
                "Usuários do sistema",
                "Configurações",
                "Só exportação (master), só os usuários desta base: usuários são criados pela tela, que mostra a senha inicial uma única vez.",
                List.of(LOGIN, TENANT, MASTER, ACTIVE, COMPANIES, CREATED_AT, LAST_LOGIN_AT));
        this.s = s;
    }

    @Override
    public boolean masterOnly() {
        return true;
    }

    @Override
    public String readRole() {
        return Roles.ROLE_USERS_MANAGE;
    }

    @Override
    public List<Line> export(Context x) {
        List<LookupItemDTO> companies = SheetLists.lookup(s, x, "companies");
        List<Line> out = new ArrayList<>();
        for (UserDTO u : s.users().list(x.who()).items()) {
            if (!Objects.equals(u.tenant(), x.who().tenant())) continue; // only the users of the open tenant
            List<String> codes = new ArrayList<>();
            if (u.companyIds() != null)
                for (Integer id : u.companyIds())
                    codes.add(SheetValues.codeById(companies, LookupItemDTO::id, LookupItemDTO::code, id));
            out.add(new Line()
                    .set(LOGIN, u.login())
                    .set(TENANT, u.tenant())
                    .set(MASTER, SheetValues.yesNoText(u.master()))
                    .set(ACTIVE, SheetValues.yesNoText(u.active()))
                    .set(COMPANIES, String.join(", ", codes))
                    .set(CREATED_AT, SheetValues.brDate(u.createdAt()))
                    .set(LAST_LOGIN_AT, SheetValues.brDate(u.lastLoginAt())));
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(LOGIN);
    }
}
