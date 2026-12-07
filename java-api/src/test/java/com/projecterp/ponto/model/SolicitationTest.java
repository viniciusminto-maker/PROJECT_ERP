package com.projecterp.ponto.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** regras do domínio das solicitações, sem banco nem HTTP (dia fixo: 30/10/2026) */
class SolicitationTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 30);
    private static final Solicitation.Photo JPG = Solicitation.photo(new byte[] {(byte) 0xFF, (byte) 0xD8, 1, 2, 3});

    private static String error(Runnable r) {
        try {
            r.run();
            return null;
        } catch (Solicitation.Invalid e) {
            return e.getMessage();
        }
    }

    @Test
    void validPunch() {
        Solicitation.NewSolicitation n = Solicitation.validate(
                5, "missing_punch", TODAY, null, List.of(" 12:00 ", ""), "esqueci de bater", null, 9L, TODAY);
        assertEquals(Solicitation.Type.MISSING_PUNCH, n.type());
        assertEquals(List.of("12:00"), n.hours());
        assertNull(n.event(), "marcação não leva evento");
        assertEquals(TODAY, n.until());
    }

    @Test
    void dateRules() {
        assertEquals(
                "Só dá para pedir por dias que já passaram (ou hoje).",
                error(() -> Solicitation.validate(
                        5, "ALLOWANCE", TODAY.plusDays(1), null, null, "médico", null, null, TODAY)));
        assertEquals(
                "Esse dia é antigo demais para pedir pelo app: fale com o RH.",
                error(() -> Solicitation.validate(
                        5, "ALLOWANCE", TODAY.minusDays(121), null, null, "médico", null, null, TODAY)));
        assertEquals(
                "Peça no máximo 31 dias por vez.",
                error(() -> Solicitation.validate(
                        5, "MEDICAL_CERTIFICATE", TODAY, TODAY.plusDays(31), null, "cirurgia", JPG, null, TODAY)));
        assertEquals(
                "O fim do atestado é antes do início.",
                error(() -> Solicitation.validate(
                        5, "MEDICAL_CERTIFICATE", TODAY, TODAY.minusDays(1), null, "cirurgia", JPG, null, TODAY)));
        assertNull(
                error(() -> Solicitation.validate(
                        5,
                        "MEDICAL_CERTIFICATE",
                        TODAY.plusDays(3),
                        TODAY.plusDays(5),
                        null,
                        "cirurgia marcada",
                        JPG,
                        null,
                        TODAY)),
                "atestado adiantado vale");
    }

    @Test
    void requestRules() {
        assertEquals(
                "Colaborador não informado.",
                error(() -> Solicitation.validate(0, "ALLOWANCE", TODAY, null, null, "x", null, null, TODAY)));
        assertEquals(
                "Escolha o que você quer pedir.",
                error(() -> Solicitation.validate(5, "FERIAS", TODAY, null, null, "x", null, null, TODAY)));
        assertEquals(
                "Informe a hora que faltou (ex.: 12:00).",
                error(() -> Solicitation.validate(
                        5, "MISSING_PUNCH", TODAY, null, List.of(), "esqueci", null, null, TODAY)));
        assertEquals(
                "Hora inválida: 25:00 (use 08:00).",
                error(() -> Solicitation.validate(
                        5, "MISSING_PUNCH", TODAY, null, List.of("25:00"), "esqueci", null, null, TODAY)));
        assertEquals(
                "No máximo 4 horas por pedido.",
                error(() -> Solicitation.validate(
                        5,
                        "MISSING_PUNCH",
                        TODAY,
                        null,
                        List.of("08:00", "12:00", "13:00", "17:00", "18:00"),
                        "esqueci",
                        null,
                        null,
                        TODAY)));
        assertEquals(
                "Escreva o motivo (ex.: esqueci de bater na volta do almoço).",
                error(() -> Solicitation.validate(5, "ALLOWANCE", TODAY, null, null, " a ", null, null, TODAY)));
        assertEquals(
                "Tire a foto do atestado.",
                error(() -> Solicitation.validate(
                        5, "MEDICAL_CERTIFICATE", TODAY, null, null, "doente", null, null, TODAY)));
    }

    @Test
    void photoFromBytes() {
        assertEquals("image/jpeg", JPG.type());
        assertEquals(
                "image/png",
                Solicitation.photo(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0, 0, 0, 0, 0})
                        .type());
        assertEquals("A foto precisa ser JPG ou PNG.", error(() -> Solicitation.photo("GIF89a....".getBytes())));
        assertEquals(
                "Foto grande demais (máx. 4 MB).",
                error(() -> Solicitation.photo(new byte[Solicitation.MAX_PHOTO + 1])));
        assertNull(Solicitation.photo(new byte[0]));
    }

    @Test
    void certificateDaysAndRejection() {
        assertEquals(3, Solicitation.days(TODAY, TODAY.plusDays(2)).size());
        assertEquals(1, Solicitation.days(TODAY, null).size());
        assertEquals(
                "Escreva o motivo da recusa (o colaborador vê no app).",
                error(() -> Solicitation.rejectionReason("ok")));
    }

    @Test
    void onlyTheEnglishValuesAreRead() {
        assertEquals(
                "Escolha o que você quer pedir.",
                error(() -> Solicitation.validate(
                        5, "MARCACAO", TODAY, null, List.of("12:00"), "esqueci", null, null, TODAY)));
        assertEquals(Solicitation.Type.MEDICAL_CERTIFICATE, Solicitation.Type.from(" medical_certificate "));
        assertEquals(Solicitation.Status.PENDING, Solicitation.Status.from("PENDING"));
        assertNull(Solicitation.Status.from("PENDENTE"));
        // the database keeps the values stored today; the API speaks English
        assertEquals("PENDENTE", Solicitation.Status.PENDING.db());
        assertEquals("MARCACAO", Solicitation.Type.MISSING_PUNCH.db());
        assertEquals(Solicitation.Status.CANCELLED, Solicitation.Status.fromDb("CANCELADA"));
        assertEquals(Solicitation.Type.MEDICAL_CERTIFICATE, Solicitation.Type.fromDb("ATESTADO"));
        assertNull(Solicitation.Type.fromDb("OUTRO"));
    }
}
