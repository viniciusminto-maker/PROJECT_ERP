package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.services.log.ChangeLogWriter;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/*
 * How a sheet talks to the services of the modules (no HTTP inside the API):
 *   - each sheet builds the request DTO of the service from the row and the registered record, with typed code (the
 *     constructor of the DTO, the values converted by SheetValues), so a renamed field breaks the build;
 *   - that DTO passes the SAME Jakarta validation the route applies to its body;
 *   - every save goes through the change log as the route would (who, module, action, what changed).
 */
@Component
@RequiredArgsConstructor
public class SheetBridge {
    private final Validator validator;
    private final ChangeLogWriter changeLog;

    /** the request DTO of a service, validated as the route validates its body */
    public <T> T valid(T body) {
        Set<ConstraintViolation<T>> violations = validator.validate(body);
        if (!violations.isEmpty())
            throw new SheetException(violations.iterator().next().getMessage());
        return body;
    }

    /** a save of the row, written to the change log as the route of the same change (method and path) */
    public <T> T save(String method, String route, Object body, Supplier<T> work) {
        return changeLog.around(method, route, body, work);
    }
}
