package com.projecterp.ponto.exceptions;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.log4j.Log4j2;
import org.jooq.exception.IntegrityConstraintViolationException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

/*
 * The single error handler of the Spring MVC routes (ADR-004). Body: { status, message, code, errors|details }.
 * The message is what the user sees (PT-BR); the log gets ExUtils.formatEx (never the client).
 */
@RestControllerAdvice(basePackages = "com.projecterp.ponto.controllers")
@Log4j2
public class GlobalExceptionHandler {

    private static ResponseEntity<Map<String, Object>> respond(
            HttpStatusCode status, String message, String code, String extraKey, Object extra) {
        return ResponseEntity.status(status).body(ErrorResponses.body(status.value(), message, code, extraKey, extra));
    }

    /* stable codes of an invalid field (details.fields[].code), from the Jakarta constraint that refused it */
    static final String REQUIRED = "REQUIRED";
    static final String SIZE = "SIZE";
    static final String RANGE = "RANGE";
    static final String FORMAT = "FORMAT";
    static final String INVALID = "INVALID";

    private static final Map<String, String> CONSTRAINT_CODES = Map.ofEntries(
            Map.entry("NotNull", REQUIRED),
            Map.entry("NotBlank", REQUIRED),
            Map.entry("NotEmpty", REQUIRED),
            Map.entry("Size", SIZE),
            Map.entry("Length", SIZE),
            Map.entry("Min", RANGE),
            Map.entry("Max", RANGE),
            Map.entry("DecimalMin", RANGE),
            Map.entry("DecimalMax", RANGE),
            Map.entry("Positive", RANGE),
            Map.entry("PositiveOrZero", RANGE),
            Map.entry("Negative", RANGE),
            Map.entry("NegativeOrZero", RANGE),
            Map.entry("Range", RANGE),
            Map.entry("Digits", RANGE),
            Map.entry("Pattern", FORMAT),
            Map.entry("Email", FORMAT),
            Map.entry("typeMismatch", FORMAT));

    /** the stable code of a constraint (simple annotation name, e.g. "NotNull"); INVALID when not mapped */
    static String codeOf(String constraint) {
        return constraint == null ? INVALID : CONSTRAINT_CODES.getOrDefault(constraint, INVALID);
    }

    /** an invalid field: the text (PT-BR, in errors) and the stable code (in details.fields) */
    record InvalidField(String message, String code) {}

    /** 400 naming every invalid field in the message, with the same code for every field (tests, old callers) */
    static ResponseEntity<Map<String, Object>> invalidFields(Map<String, String> errors) {
        Map<String, InvalidField> fields = new LinkedHashMap<>();
        errors.forEach((field, message) -> fields.put(field, new InvalidField(message, INVALID)));
        return invalid(fields);
    }

    /**
     * 400 naming every invalid field in the message ("Campos inválidos: employeeId obrigatório."), the texts by field in
     * errors (as always) and, for the clients that should not depend on the text, details.fields = [{field, code}]
     * (field = the JSON name or path, code = REQUIRED | SIZE | RANGE | FORMAT | INVALID), the shape of the details of a
     * business rule.
     */
    static ResponseEntity<Map<String, Object>> invalid(Map<String, InvalidField> fields) {
        StringBuilder message = new StringBuilder("Campos inválidos");
        String separator = ": ";
        Map<String, String> errors = new LinkedHashMap<>();
        List<Map<String, String>> details = new ArrayList<>();
        for (Map.Entry<String, InvalidField> f : fields.entrySet()) {
            String text = f.getValue().message();
            message.append(separator).append(f.getKey());
            if (text != null && !text.isBlank()) message.append(' ').append(text);
            separator = "; ";
            errors.put(f.getKey(), text);
            Map<String, String> detail = new LinkedHashMap<>();
            detail.put("field", f.getKey());
            detail.put("code", f.getValue().code());
            details.add(detail);
        }
        Map<String, Object> body = ErrorResponses.body(
                HttpStatus.BAD_REQUEST.value(), message.append('.').toString(), "INVALID_FIELDS", "errors", errors);
        body.put("details", Map.of("fields", details));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(ApiErrorException.class)
    public ResponseEntity<Map<String, Object>> handleApiError(ApiErrorException exception) {
        log.warn("API error [{}] {}", exception.getCode(), exception.getStatus().value());
        return respond(
                exception.getStatus(), exception.getMessage(), exception.getCode(), "details", exception.getDetails());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidBody(MethodArgumentNotValidException exception) {
        Map<String, InvalidField> fields = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors())
            fields.putIfAbsent(error.getField(), new InvalidField(error.getDefaultMessage(), codeOf(error.getCode())));
        return invalid(fields);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidParameters(HandlerMethodValidationException exception) {
        Map<String, InvalidField> fields = new LinkedHashMap<>();
        exception.getParameterValidationResults().forEach(result -> result.getResolvableErrors()
                .forEach(error -> fields.putIfAbsent(
                        result.getMethodParameter().getParameterName(),
                        new InvalidField(error.getDefaultMessage(), codeOf(constraintOf(error))))));
        return invalid(fields);
    }

    // the most generic code of a resolvable error is the constraint name ("Positive"; "Size.days", "Size" -> "Size")
    private static String constraintOf(MessageSourceResolvable error) {
        String[] codes = error.getCodes();
        return codes == null || codes.length == 0 ? null : codes[codes.length - 1];
    }

    /** a constraint checked outside Spring MVC's own validation (a @Validated bean): 400 as the others, not 500 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConstraintViolation(ConstraintViolationException exception) {
        Map<String, InvalidField> fields = new LinkedHashMap<>();
        if (exception.getConstraintViolations() != null)
            for (ConstraintViolation<?> violation : exception.getConstraintViolations())
                fields.putIfAbsent(
                        leafName(violation),
                        new InvalidField(
                                violation.getMessage(),
                                codeOf(violation
                                        .getConstraintDescriptor()
                                        .getAnnotation()
                                        .annotationType()
                                        .getSimpleName())));
        return invalid(fields);
    }

    // the field of a violation: the last named node of its path ("save.body.code" -> "code")
    private static String leafName(ConstraintViolation<?> violation) {
        String name = "";
        for (Path.Node node : violation.getPropertyPath()) if (node.getName() != null) name = node.getName();
        return name;
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> handleMissingParameter(
            MissingServletRequestParameterException exception) {
        return invalid(Map.of(exception.getParameterName(), new InvalidField("obrigatório", REQUIRED)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return invalid(Map.of(exception.getName(), new InvalidField("formato inválido", FORMAT)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableBody(HttpMessageNotReadableException exception) {
        String field = exception.getCause() instanceof MismatchedInputException mismatch ? fieldPath(mismatch) : "";
        return respond(
                HttpStatus.BAD_REQUEST,
                field.isEmpty()
                        ? "Requisição inválida."
                        : "Requisição inválida: campo " + field + " com formato inválido.",
                "INVALID_JSON",
                "details",
                field.isEmpty() ? null : Map.of("field", field));
    }

    // built from property names and indexes only: the exception message carries Java types and the value sent
    private static String fieldPath(MismatchedInputException exception) {
        StringBuilder path = new StringBuilder();
        for (JacksonException.Reference reference : exception.getPath()) {
            if (reference.getPropertyName() != null) {
                if (!path.isEmpty()) path.append('.');
                path.append(reference.getPropertyName());
            } else if (reference.getIndex() >= 0)
                path.append('[').append(reference.getIndex()).append(']');
        }
        return path.toString();
    }

    @ExceptionHandler({DataIntegrityViolationException.class, IntegrityConstraintViolationException.class})
    public ResponseEntity<Map<String, Object>> handleIntegrityViolation(Exception exception) {
        boolean duplicate =
                exception instanceof DuplicateKeyException || "23505".equals(ExUtils.findSqlState(exception));
        log.error(ExUtils.formatEx(exception));
        return duplicate
                ? respond(HttpStatus.CONFLICT, "Registro duplicado.", "DUPLICATED", null, null)
                : respond(HttpStatus.BAD_REQUEST, "Dados inválidos.", "INVALID_DATA", null, null);
    }

    @ExceptionHandler({AuthorizationDeniedException.class, AccessDeniedException.class})
    public ResponseEntity<Map<String, Object>> handleAccessDenied(Exception exception) {
        log.warn("Access denied: {}", exception.getClass().getSimpleName());
        return respond(HttpStatus.FORBIDDEN, "Sem permissão para esta operação.", "FORBIDDEN", null, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleException(Exception exception) {
        // Spring's own web errors (415, 406, 405...) keep their status, without the internal detail
        if (exception instanceof ErrorResponse error && error.getStatusCode().value() < 500)
            return respond(error.getStatusCode(), "Requisição inválida.", "BAD_REQUEST", null, null);
        log.error(ExUtils.formatEx(exception));
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Erro no servidor.", "INTERNAL_ERROR", null, null);
    }
}
