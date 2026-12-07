package com.projecterp.ponto.services.registrations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.registrations.ParametersDAO;
import java.util.List;
import org.junit.jupiter.api.Test;

/** review of #18: a new parameter can always be created while the base has any parameter, even every one deleted */
class SimpleParameterModelTest {

    private static ParametersDAO.ParameterRow row(int id) {
        return new ParametersDAO.ParameterRow(id, id, "P" + id, null, null, null, null);
    }

    @Test
    void everyParameterDeletedTheFirstDeletedOneIsTheModel() {
        ParametersDAO parameters = mock(ParametersDAO.class);
        when(parameters.active()).thenReturn(List.of());
        when(parameters.first()).thenReturn(row(7));
        SimpleParameterService service = new SimpleParameterService(parameters, null, null, null, null);
        assertEquals(7, service.model("overtime"));
    }

    @Test
    void noParameterAtAllIsAClearError() {
        ParametersDAO parameters = mock(ParametersDAO.class);
        when(parameters.active()).thenReturn(List.of());
        when(parameters.first()).thenReturn(null);
        SimpleParameterService service = new SimpleParameterService(parameters, null, null, null, null);
        assertThrows(RuntimeException.class, () -> service.model("overtime"));
    }
}
