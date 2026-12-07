package com.projecterp.ponto.dao.imports;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/*
 * Date-times of the Saturno (SQL Server datetime/datetime2/smalldatetime) are read as LocalDateTime straight from the
 * driver, never through java.sql.Timestamp and the JVM zone: 2018-11-04 00:30 (first hour of a daylight saving day in
 * Sao Paulo, a time that does not exist there) stays 00:30, as the old pyodbc import kept it.
 */
class SaturnoDAOTest {

    @Test
    void dateTimeColumnsAreReadWithoutTheJvmZone() throws Exception {
        ResultSetMetaData md = mock(ResultSetMetaData.class);
        when(md.getColumnCount()).thenReturn(4);
        when(md.getColumnTypeName(1)).thenReturn("datetime");
        when(md.getColumnTypeName(2)).thenReturn("varchar");
        when(md.getColumnTypeName(3)).thenReturn("SMALLDATETIME");
        when(md.getColumnTypeName(4)).thenReturn("date");
        boolean[] wallClock = SaturnoDAO.wallClockColumns(md);
        assertArrayEquals(new boolean[] {false, true, false, true, false}, wallClock);

        ResultSet r = mock(ResultSet.class);
        LocalDateTime gap = LocalDateTime.of(2018, 11, 4, 0, 30);
        when(r.getObject(1, LocalDateTime.class)).thenReturn(gap);
        when(r.getObject(2)).thenReturn("JOAO");
        assertEquals(gap, SaturnoDAO.targetValue(SaturnoDAO.read(r, 1, wallClock)));
        assertEquals("2018-11-04 00:30:00", SaturnoDAO.jsonValue(SaturnoDAO.read(r, 1, wallClock)));
        assertEquals("JOAO", SaturnoDAO.read(r, 2, wallClock));
        verify(r, never()).getObject(1);
        verify(r, never()).getTimestamp(anyInt());
    }
}
