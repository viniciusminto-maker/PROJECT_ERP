package com.projecterp.ponto.services.dayopening;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.dayopening.DayOpeningDAO;
import com.projecterp.ponto.exceptions.BusinessException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

/** day opening: every active employee is opened and calculated; one error does not stop the others; no engine, nothing */
class DayOpeningServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 3);
    private static final LocalDateTime BEGIN = TODAY.atStartOfDay();
    private static final LocalDateTime END = TODAY.atTime(23, 59, 59);

    private final CalculationRoutinesDAO routines = mock(CalculationRoutinesDAO.class);
    private final DayOpeningDAO dao = mock(DayOpeningDAO.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final DayOpeningService service = new DayOpeningService(routines, dao, tx);

    @Test
    void opensAllAndContinuesOnError() {
        when(tx.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(routines.engineAvailable()).thenReturn(true);
        when(dao.activeEmployees()).thenReturn(List.of(1, 2, 3));
        doThrow(new BusinessException("horário sem escala")).when(routines).recalculate(2, BEGIN, END);

        DayOpeningService.Result r = service.execute(TODAY);

        assertEquals(2, r.opened());
        verify(routines).recalculate(1, BEGIN, END);
        verify(routines).recalculate(3, BEGIN, END);
        assertEquals(List.of("2: horário sem escala"), r.failures());
    }

    @Test
    void noEngineDoesNothing() {
        when(routines.engineAvailable()).thenReturn(false);
        assertEquals(0, service.execute(TODAY).opened());
        verify(routines, never()).recalculate(anyInt(), any(), any());
    }
}
