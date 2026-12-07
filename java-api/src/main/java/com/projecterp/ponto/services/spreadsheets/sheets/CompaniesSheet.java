package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.brDate;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.isoDate;

import com.projecterp.ponto.dtos.registrations.CompanyDTO;
import com.projecterp.ponto.dtos.registrations.CompanySaveDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Key;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetRoutes;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Companies. Key: code; an existing code changes the company, a new one creates it. */
public final class CompaniesSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "número da empresa", "1");
    private static final Column LEGAL_NAME = required("Razão social", "legalName", "", "EMPRESA EXEMPLO LTDA");
    private static final Column TRADE_NAME = optional("Nome fantasia", "tradeName", "", "EXEMPLO");
    private static final Column DOCUMENT_TYPE =
            optional("Tipo do documento", "documentType", "CNPJ ou CPF (vazio = CNPJ)", "CNPJ");
    private static final Column DOCUMENT =
            required("CNPJ/CPF", "document", "com ou sem pontuação; CNPJ alfanumérico aceito", "12.345.678/0001-95");
    private static final Column CEI = optional("CEI", "cei", "", "");
    private static final Column CAEPF = optional("CAEPF", "caepf", "14 dígitos", "");
    private static final Column CNO = optional("CNO", "cno", "12 dígitos", "");
    private static final Column STATE_REGISTRATION = optional("Inscrição estadual", "stateRegistration", "", "");
    private static final Column ZIP_CODE = optional("CEP", "zipCode", "8 dígitos", "15910-000");
    private static final Column ADDRESS = optional("Endereço", "address", "rua/avenida", "RUA DAS FLORES");
    private static final Column NUMBER = optional("Número", "number", "", "100");
    private static final Column COMPLEMENT = optional("Complemento", "complement", "", "");
    private static final Column DISTRICT = optional("Bairro", "district", "", "CENTRO");
    private static final Column CITY = optional("Cidade", "city", "nome da cidade (com a UF ao lado)", "MONTE ALTO");
    private static final Column STATE = optional("UF", "state", "sigla", "SP");
    private static final Column PHONE = optional("Telefone", "phone", "", "");
    private static final Column PERIOD_START = optional("Início do período", "periodStart", "dd/mm/aaaa", "");
    private static final Column PERIOD_END = optional("Fim do período", "periodEnd", "dd/mm/aaaa", "");

    private static final Key<List<CompanyDTO>> COMPANIES = Key.of("companies");

    private final SheetServices s;

    public CompaniesSheet(SheetServices s) {
        super(
                "companies",
                "Empresas",
                "Cadastros",
                "Chave: Código. Código já cadastrado altera a empresa; código novo cria.",
                List.of(
                        CODE,
                        LEGAL_NAME,
                        TRADE_NAME,
                        DOCUMENT_TYPE,
                        DOCUMENT,
                        CEI,
                        CAEPF,
                        CNO,
                        STATE_REGISTRATION,
                        ZIP_CODE,
                        ADDRESS,
                        NUMBER,
                        COMPLEMENT,
                        DISTRICT,
                        CITY,
                        STATE,
                        PHONE,
                        PERIOD_START,
                        PERIOD_END));
        this.s = s;
    }

    @Override
    public String readRole() {
        return Roles.ROLE_REGISTRATIONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_REGISTRATIONS_WRITE;
    }

    private List<CompanyDTO> all(Context x) {
        return x.memo(COMPANIES, () -> s.companies().list(x.who()));
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (CompanyDTO e : all(x))
            out.add(new Line()
                    .set(CODE, code(e.code()))
                    .set(LEGAL_NAME, e.legalName())
                    .set(TRADE_NAME, e.tradeName())
                    .set(DOCUMENT_TYPE, e.documentType())
                    .set(DOCUMENT, e.document())
                    .set(CEI, e.cei())
                    .set(CAEPF, e.caepf())
                    .set(CNO, e.cno())
                    .set(STATE_REGISTRATION, e.stateRegistration())
                    .set(ZIP_CODE, e.zipCode())
                    .set(ADDRESS, e.address())
                    .set(NUMBER, e.number())
                    .set(COMPLEMENT, e.complement())
                    .set(DISTRICT, e.district())
                    .set(CITY, e.city())
                    .set(STATE, e.state())
                    .set(PHONE, e.phone())
                    .set(PERIOD_START, brDate(e.periodStart()))
                    .set(PERIOD_END, brDate(e.periodEnd())));
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), CompanyDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE);
        CompanyDTO listed = SheetValues.find(all(x), e -> code(e.code()).equals(r.text(CODE)));
        Integer id = listed == null ? null : listed.id();
        CompanyDTO current = id == null ? null : s.companies().getById(id, x.who());
        CompanySaveDTO body = s.bridge().valid(body(r, current));
        if (id == null) {
            s.bridge().save(SheetRoutes.POST, SheetRoutes.COMPANIES, body, () -> s.companies()
                    .create(body, x.who()));
            x.forget(COMPANIES);
            return Saved.CREATED;
        }
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.COMPANIES, id), body, () -> s.companies()
                .update(id, body, x.who()));
        return Saved.UPDATED;
    }

    /** the filled columns over the registered company (a new city drops the city id; the logo stays as it is) */
    private static CompanySaveDTO body(Row r, CompanyDTO current) {
        String periodStart = r.has(PERIOD_START) ? isoDate(r.text(PERIOD_START), "Início do período") : null;
        String periodEnd = r.has(PERIOD_END) ? isoDate(r.text(PERIOD_END), "Fim do período") : null;
        return new CompanySaveDTO(
                r.has(CODE) ? SheetValues.integer(r.text(CODE)) : get(current, CompanyDTO::code),
                r.textOr(LEGAL_NAME, get(current, CompanyDTO::legalName)),
                r.textOr(TRADE_NAME, get(current, CompanyDTO::tradeName)),
                r.textOr(DOCUMENT_TYPE, get(current, CompanyDTO::documentType)),
                r.textOr(DOCUMENT, get(current, CompanyDTO::document)),
                r.textOr(CEI, get(current, CompanyDTO::cei)),
                r.textOr(CAEPF, get(current, CompanyDTO::caepf)),
                r.textOr(CNO, get(current, CompanyDTO::cno)),
                r.textOr(STATE_REGISTRATION, get(current, CompanyDTO::stateRegistration)),
                r.textOr(ZIP_CODE, get(current, CompanyDTO::zipCode)),
                r.textOr(ADDRESS, get(current, CompanyDTO::address)),
                r.textOr(NUMBER, get(current, CompanyDTO::number)),
                r.textOr(COMPLEMENT, get(current, CompanyDTO::complement)),
                r.textOr(DISTRICT, get(current, CompanyDTO::district)),
                r.has(CITY) ? null : get(current, CompanyDTO::cityId),
                r.textOr(CITY, get(current, CompanyDTO::city)),
                r.textOr(STATE, get(current, CompanyDTO::state)),
                r.textOr(PHONE, get(current, CompanyDTO::phone)),
                get(current, CompanyDTO::hourBankReceiptMessage),
                r.has(PERIOD_START) ? SheetValues.date(periodStart) : get(current, CompanyDTO::periodStart),
                r.has(PERIOD_END) ? SheetValues.date(periodEnd) : get(current, CompanyDTO::periodEnd),
                null,
                null);
    }
}
