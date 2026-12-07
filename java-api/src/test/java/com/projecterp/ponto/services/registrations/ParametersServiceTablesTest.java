package com.projecterp.ponto.services.registrations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import com.projecterp.ponto.dao.registrations.OvertimeTablesDAO;
import com.projecterp.ponto.dao.registrations.ParametersDAO;
import com.projecterp.ponto.dao.registrations.RegistrationEventsDAO;
import com.projecterp.ponto.dao.registrations.RegistrationLookupsDAO;
import com.projecterp.ponto.dtos.registrations.ParameterCalculationsDTO;
import com.projecterp.ponto.dtos.registrations.ParameterSaveDTO;
import org.junit.jupiter.api.Test;

/** The overtime table ids of a parameter are stored as the legacy did: the chosen night table 0 stays 0. */
class ParametersServiceTablesTest {
    private final RegistrationEventsDAO events = mock(RegistrationEventsDAO.class);
    private final ParametersService service = new ParametersService(
            mock(ParametersDAO.class),
            events,
            mock(RegistrationLookupsDAO.class),
            new OvertimeTablesService(mock(OvertimeTablesDAO.class), events));

    private static ParametersDAO.CalculationValues calc() {
        return new ParametersDAO.CalculationValues(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, false, false, false, null, null, null, null, null);
    }

    private static ParameterCalculationsDTO chosen(Integer day, Integer night) {
        return new ParameterCalculationsDTO(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, day, night);
    }

    private ParametersDAO.CalculationValues stored(Integer night) {
        var c = chosen(3, night);
        return service.withTables(calc(), new ParameterSaveDTO(1, "P", null, c, null, null, null, null), c);
    }

    @Test
    void nightTableIdIsStoredAsSent() {
        assertEquals(0, stored(0).nightTableId());
        assertNull(stored(null).nightTableId());
        assertEquals(8, stored(8).nightTableId());
        assertEquals(3, stored(8).dayTableId());
    }

    @Test
    void withoutTheDayTableTheScreenMessageComesInsteadOfAnError() {
        var c = chosen(null, null);
        var e = org.junit.jupiter.api.Assertions.assertThrows(
                com.projecterp.ponto.exceptions.BusinessException.class,
                () -> service.withTables(calc(), new ParameterSaveDTO(1, "P", null, c, null, null, null, null), c));
        assertEquals("Informe a Tabela de Hora Extra diurna (aba Tabela de HE).", e.getMessage());
    }
}
