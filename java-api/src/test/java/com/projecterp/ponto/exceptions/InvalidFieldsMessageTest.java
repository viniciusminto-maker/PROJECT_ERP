package com.projecterp.ponto.exceptions;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class InvalidFieldsMessageTest {
    @Test
    void messageNamesEveryInvalidField() {
        Map<String, String> errors = new LinkedHashMap<>();
        errors.put("employeeId", "obrigatório");
        errors.put("start", "formato inválido");
        var body = GlobalExceptionHandler.invalidFields(errors).getBody();
        assertEquals("Campos inválidos: employeeId obrigatório; start formato inválido.", body.get("message"));
        assertEquals("INVALID_FIELDS", body.get("code"));
        assertEquals(errors, body.get("errors"));
    }

    @Test
    void detailsCarryTheFieldAndAStableCode() {
        Map<String, GlobalExceptionHandler.InvalidField> fields = new LinkedHashMap<>();
        fields.put("employeeId", new GlobalExceptionHandler.InvalidField("Colaborador obrigatório.", "REQUIRED"));
        fields.put("punches[0].localId", new GlobalExceptionHandler.InvalidField("Identificador inválido.", "SIZE"));
        var body = GlobalExceptionHandler.invalid(fields).getBody();
        assertEquals(400, body.get("status"));
        assertEquals("INVALID_FIELDS", body.get("code"));
        assertEquals(
                Map.of("employeeId", "Colaborador obrigatório.", "punches[0].localId", "Identificador inválido."),
                body.get("errors"));
        assertEquals(
                Map.of(
                        "fields",
                        List.of(
                                Map.of("field", "employeeId", "code", "REQUIRED"),
                                Map.of("field", "punches[0].localId", "code", "SIZE"))),
                body.get("details"));
    }

    @Test
    void constraintsMapToStableCodes() {
        assertEquals("REQUIRED", GlobalExceptionHandler.codeOf("NotNull"));
        assertEquals("REQUIRED", GlobalExceptionHandler.codeOf("NotBlank"));
        assertEquals("SIZE", GlobalExceptionHandler.codeOf("Size"));
        assertEquals("RANGE", GlobalExceptionHandler.codeOf("Positive"));
        assertEquals("FORMAT", GlobalExceptionHandler.codeOf("Pattern"));
        assertEquals("FORMAT", GlobalExceptionHandler.codeOf("typeMismatch"));
        assertEquals("INVALID", GlobalExceptionHandler.codeOf("AssertTrue"));
        assertEquals("INVALID", GlobalExceptionHandler.codeOf(null));
    }
}
