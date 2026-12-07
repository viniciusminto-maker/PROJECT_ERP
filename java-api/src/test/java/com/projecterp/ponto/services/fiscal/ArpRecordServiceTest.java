package com.projecterp.ponto.services.fiscal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.fiscal.ArpDAO;
import com.projecterp.ponto.dao.fiscal.ArpDAO.ArpRecord;
import com.projecterp.ponto.model.AfdLayout;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** ARP of the REP-P: one NSR sequence per establishment, types 2/5 only when needed, the chained hash of the type 7. */
class ArpRecordServiceTest {
    static final ArpRecordService.Establishment EST =
            new ArpRecordService.Establishment(1, "EMPRESA TESTE", "1", "12345678000195", "", "RP12345678000195");
    static final LocalDateTime PUNCH = LocalDateTime.of(2026, 11, 20, 8, 1, 15);
    static final LocalDateTime RECORDED = LocalDateTime.of(2026, 11, 20, 8, 1, 16);

    @Test
    void firstPunchWritesEmployerEmployeeAndPunchInSequence() {
        ArpDAO dao = mock(ArpDAO.class);
        when(dao.hasRecords(EST.serial())).thenReturn(true);
        when(dao.config()).thenReturn(new ArpDAO.ConfigRow("BR5120", "12345678909", "Rua A"));
        when(dao.nextNsr(EST.serial())).thenReturn(1L, 2L, 3L);
        ArpRecordService.ArpPunch p = new ArpRecordService(dao)
                .registerPunch(new ArpRecordService.PunchInput(
                        EST, "12345678909", "Maria", PUNCH, "01", false, RECORDED, null, false));
        ArgumentCaptor<ArpRecord> c = ArgumentCaptor.forClass(ArpRecord.class);
        verify(dao, atLeastOnce()).insertRecord(c.capture());
        List<ArpRecord> regs = c.getAllValues();
        assertEquals(
                List.of((short) 2, (short) 5, (short) 7),
                regs.stream().map(ArpRecord::type).toList());
        assertEquals("000000003", p.nsr());
        ArpRecord t2 = regs.get(0);
        String base2 = t2.line().substring(0, t2.line().length() - 4);
        assertEquals(AfdLayout.crc16(base2), t2.line().substring(t2.line().length() - 4), "CRC-16 of the type 2");
        assertTrue(regs.get(1).line().startsWith("0000000025"), "type 5 with NSR 2");
        assertEquals("I", regs.get(1).line().substring(34, 35), "inclusion on the first punch");
        String base7 = "0000000037" + AfdLayout.dh(PUNCH) + "012345678909" + AfdLayout.dh(RECORDED) + "01" + "0";
        assertEquals(AfdLayout.sha256Latin1(base7), p.hash(), "first type 7: hash without a previous one");
        assertEquals(base7 + p.hash(), regs.get(2).line());
    }

    @Test
    void nextPunchOfTheSameEmployeeWritesOnlyTheChainedPunch() {
        ArpDAO dao = mock(ArpDAO.class);
        when(dao.hasRecords(EST.serial())).thenReturn(true);
        when(dao.config()).thenReturn(new ArpDAO.ConfigRow(null, null, null));
        when(dao.lastKey(eq(EST.serial()), eq(ArpRecordService.EMPLOYER), isNull()))
                .thenReturn(String.join("|", "1", EST.doc(), "", EST.name(), ""));
        when(dao.hasType(EST.serial(), ArpRecordService.EMPLOYEE, "012345678909"))
                .thenReturn(true);
        when(dao.lastKey(EST.serial(), ArpRecordService.EMPLOYEE, "012345678909"))
                .thenReturn("MARIA");
        when(dao.nextNsr(EST.serial())).thenReturn(10L);
        when(dao.lastPunchHash(EST.serial())).thenReturn("abc");
        ArpRecordService.ArpPunch p = new ArpRecordService(dao)
                .registerPunch(new ArpRecordService.PunchInput(
                        EST, "12345678909", "maria ", PUNCH, "09", true, RECORDED, null, false));
        ArgumentCaptor<ArpRecord> c = ArgumentCaptor.forClass(ArpRecord.class);
        verify(dao).insertRecord(c.capture());
        ArpRecord r = c.getValue();
        assertEquals(7, r.type());
        assertEquals("05", r.collector(), "unknown collector becomes 05");
        String base = "0000000107" + AfdLayout.dh(PUNCH) + "012345678909" + AfdLayout.dh(RECORDED) + "05" + "1";
        assertEquals(AfdLayout.sha256Latin1(base + "abc"), p.hash(), "chained with the previous type 7");
    }

    @Test
    void anEstablishmentWithNewPunchesIsNotMigrated() {
        ArpDAO dao = mock(ArpDAO.class);
        when(dao.newPunchCount(EST.serial())).thenReturn(3);
        ArpRecordService.SerialMigration m = new ArpRecordService(dao).migrateSerial(EST, new ArrayList<>());
        assertEquals(0, m.migrated());
        assertEquals("o estabelecimento já tem batidas novas", m.reason());
        verify(dao, never()).insertRecord(any());
        verify(dao, never()).originExists(anyString());
    }

    @Test
    void trailerCountsEachType() {
        assertEquals(
                "999999999000000001000000000000000000000000001000000000000000002" + "9",
                ArpRecordService.trailer(List.of(2, 5, 7, 7)));
    }
}
