package com.projecterp.ponto.services.clocking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.clocking.ClockingDAO;
import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dtos.clocking.MirrorDTO;
import com.projecterp.ponto.dtos.clocking.RawPunchDTO;
import com.projecterp.ponto.dtos.clocking.SyncPunchesDTO;
import com.projecterp.ponto.dtos.clocking.SyncPunchesResultDTO;
import com.projecterp.ponto.model.PunchTimeRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.fiscal.ArpRecordService;
import com.projecterp.ponto.services.fiscal.ReceiptService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.Constants;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

/** The punch: duplicate window, the app queue refusals (time, unknown employee, device scope) and the time mirror. */
class ClockingServiceTest {
    final ClockingDAO clocking = mock(ClockingDAO.class);
    final ArpRecordService arp = mock(ArpRecordService.class);
    final ClockingService service = new ClockingService(
            clocking,
            arp,
            mock(ReceiptService.class),
            mock(CalculationRoutinesDAO.class),
            new CompanyScopeService(mock(CompanyScopeDAO.class)),
            mock(FaceLearningPort.class),
            new PunchQueue(),
            mock(PlatformTransactionManager.class));

    static CredentialsDTO device(List<Integer> companies) {
        return new CredentialsDTO(
                null, null, "device:x", "acme", "s", companies, false, true, 9L, null, Set.of(), "127.0.0.1");
    }

    @Test
    void aPunchWithinOneMinuteOfTheLastIsNotDuplicated() {
        LocalDateTime at = LocalDateTime.of(2026, 11, 20, 8, 0, 30);
        RawPunchDTO last =
                new RawPunchDTO(1, "000000007", "WEB", null, "123", at.minusSeconds(20), null, null, null, true);
        when(clocking.punchPerson(5)).thenReturn(new ClockingDAO.PunchPersonRow(null, "12345678909", "Ana", false));
        when(clocking.recentPunch(5, "WEB", at)).thenReturn(new ClockingDAO.RecentPunchRow(last, 20));
        ClockingService.SavedPunch s = service.saveRaw(
                new ClockingService.RawRequest(5, "WEB", "WEB-FACE", "Reconhecimento Facial", at, "02", false));
        assertTrue(s.duplicate());
        assertEquals("Batida já registrada há 20 segundo(s); não foi duplicada.", s.warning());
        verify(clocking, never()).insertRaw(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void companyWithoutDocumentStillSavesTheRawPunchWithAWarning() {
        LocalDateTime at = LocalDateTime.of(2026, 11, 20, 8, 0);
        when(clocking.punchPerson(5)).thenReturn(new ClockingDAO.PunchPersonRow(123L, "12345678909", "Ana", false));
        when(clocking.nextNsr("APK")).thenReturn(42L);
        ClockingService.SavedPunch s =
                service.saveRaw(new ClockingService.RawRequest(5, "APK", "Android", "APK:1", at, "01", false));
        assertEquals("000000042", s.nsr());
        assertEquals(ClockingService.NO_COMPANY_DOC_WARNING, s.warning());
        verify(clocking).lockSerial("APK");
        verify(clocking).insertRaw("000000042", "APK", 123L, "12345678909", at, "Android", "APK:1", null);
    }

    @Test
    void appQueueRefusesFutureTimesUnknownEmployeesAndOtherCompanies() {
        when(clocking.person(1)).thenReturn(new ClockingDAO.PersonRow("Ana", 2, "1"));
        String future = LocalDateTime.now(Constants.ZONE).plusHours(1).toString();
        SyncPunchesResultDTO r = service.syncPunches(
                new SyncPunchesDTO(List.of(
                        new SyncPunchesDTO.AppPunch("a", 1, future, null, null, null),
                        new SyncPunchesDTO.AppPunch("b", 99, null, null, null, null),
                        new SyncPunchesDTO.AppPunch("c", 1, null, null, null, null),
                        new SyncPunchesDTO.AppPunch(" ", 1, null, null, null, null))),
                device(List.of(1)));
        assertEquals(
                "hora da batida no futuro (confira a data e a hora do aparelho)",
                r.rejected().get("a"));
        assertEquals("colaborador não encontrado", r.rejected().get("b"));
        assertEquals(
                "colaborador fora das empresas deste aparelho", r.rejected().get("c"));
        assertEquals(3, r.rejected().size(), "an empty localId is skipped");
        verify(clocking, never()).lockSerial(anyString());
        verify(clocking, never())
                .insertLocation(anyString(), anyInt(), any(), any(Double.class), any(Double.class), any());
    }

    /*
     * The app (3.2.0 and the punches 3.1.0 left in its queue) sends punchTime = toISOString() (UTC, "Z", milliseconds)
     * and no offline flag: the raw punch, the ARP and the GPS get the Sao Paulo wall-clock time to the second (never 3 h
     * ahead), and a punch older than 3 minutes is offline in the ARP, as the old dtMarc did.
     */
    @Test
    void appPunchInUtcIsSavedAsTheSaoPauloTimeAndOfflineByItsAge() {
        LocalDateTime local = LocalDateTime.now(Constants.ZONE).minusMinutes(10).withNano(0);
        String sent =
                local.atZone(Constants.ZONE).toInstant().plusMillis(123).toString(); // "...Z", as Date.toISOString()
        assertTrue(sent.endsWith("Z"), sent);
        when(clocking.appPunchBySerial("APK:rn_1")).thenReturn(null);
        when(clocking.person(5)).thenReturn(new ClockingDAO.PersonRow("Ana", 1, "12345678909"));
        when(clocking.punchPerson(5)).thenReturn(new ClockingDAO.PunchPersonRow(null, "12345678909", "Ana", false));
        ArpRecordService.Establishment est =
                new ArpRecordService.Establishment(1, "EMPRESA", "1", "12345678000199", "", "RP12345678000199");
        when(arp.establishmentOf(5)).thenReturn(est);
        LocalDateTime recorded = LocalDateTime.now(Constants.ZONE).withNano(0);
        when(arp.registerPunch(any()))
                .thenReturn(new ArpRecordService.ArpPunch("RP12345678000199", "000000010", "h", recorded));
        RawPunchDTO saved = new RawPunchDTO(
                1, "000000010", "RP12345678000199", null, "12345678909", local, "Android", "APK:rn_1", recorded, false);
        when(clocking.insertRaw(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(saved);

        SyncPunchesResultDTO r = service.syncPunches(
                new SyncPunchesDTO(List.of(new SyncPunchesDTO.AppPunch(
                        "rn_1", 5, sent, null, null, new SyncPunchesDTO.Geo(-23.5, -46.6, 12.0)))),
                device(List.of(1)));

        assertEquals("000000010", r.accepted().get("rn_1"), String.valueOf(r.rejected()));
        verify(clocking)
                .insertRaw(
                        "000000010", "RP12345678000199", null, "12345678909", local, "Android", "APK:rn_1", recorded);
        org.mockito.ArgumentCaptor<ArpRecordService.PunchInput> in =
                org.mockito.ArgumentCaptor.forClass(ArpRecordService.PunchInput.class);
        verify(arp).registerPunch(in.capture());
        assertEquals(local, in.getValue().punchTime());
        assertTrue(in.getValue().offline(), "older than 3 minutes and sent without the flag: offline");
        assertEquals(ArpRecordService.APP_COLLECTOR, in.getValue().collector());
        verify(clocking).insertLocation("APK:rn_1", 5, local, -23.5, -46.6, 12.0);
    }

    @Test
    void punchTimeWithOffsetBecomesTheBusinessLocalTime() {
        ZoneId zone = Constants.ZONE;
        assertEquals(LocalDateTime.of(2026, 11, 20, 8, 0, 1), PunchTimeRules.parse("2026-11-20T11:00:01.500Z", zone));
        assertEquals(LocalDateTime.of(2026, 11, 20, 8, 0), PunchTimeRules.parse("2026-11-20 08:00:00", zone));
        assertNull(PunchTimeRules.parse("ontem", zone));
        assertEquals("hora da batida inválida", PunchTimeRules.outsideWindow(null, LocalDateTime.now()));
    }

    @Test
    void mirrorSlotsTakeTheClosestPlannedTimeAndHoursCountPairs() {
        MirrorDTO.Planned plan = new MirrorDTO.Planned(480d, 720d, 780d, 1020d);
        LocalDateTime d = LocalDateTime.of(2026, 11, 20, 0, 0);
        List<ClockingDAO.MirrorPunchRow> punches = List.of(
                new ClockingDAO.MirrorPunchRow(1, d.withHour(8).withMinute(5), d.toLocalDate(), 1, "O", null, false, 0),
                new ClockingDAO.MirrorPunchRow(2, d.withHour(12), d.toLocalDate(), 1, "O", null, false, 0),
                new ClockingDAO.MirrorPunchRow(3, d.withHour(13), d.toLocalDate(), 1, "O", null, true, 0));
        List<MirrorDTO.Slot> slots = MirrorService.slots(punches, plan);
        assertEquals(485d, slots.get(0).minute());
        assertEquals(5d, slots.get(0).delay());
        assertEquals(720d, slots.get(1).minute());
        assertNull(slots.get(2).minute(), "a deleted punch takes no slot");
        MirrorDTO.Hours h = MirrorService.hours(punches, List.of(), false);
        assertEquals(235d, h.workedMinutes());
        assertEquals(235d - 480, h.balanceMinutes());
    }
}
