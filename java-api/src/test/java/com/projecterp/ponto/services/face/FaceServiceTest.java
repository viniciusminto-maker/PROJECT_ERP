package com.projecterp.ponto.services.face;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.face.FaceDAO;
import com.projecterp.ponto.dtos.face.FaceLearnResultDTO;
import com.projecterp.ponto.utils.FaceUtils;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/* Learning of the face registration: the same refusals and the same kept samples as the legacy FaceService. */
class FaceServiceTest {
    private final FaceDAO dao = mock(FaceDAO.class);
    private final FaceService service = new FaceService(dao);

    private static double[] unit(int axis, double noise) {
        double[] d = new double[128];
        d[axis] = 1;
        d[(axis + 1) % 128] = noise;
        return d;
    }

    private static List<Double> list(double[] d) {
        List<Double> l = new ArrayList<>();
        for (double x : d) l.add(x);
        return l;
    }

    @Test
    void invalidSampleIsRefused() {
        assertEquals(
                "amostra inválida", service.learnSample(1, List.of(1.0, 2.0)).reason());
    }

    @Test
    void withoutRegistrationIsRefused() {
        when(dao.enrolledFace(eq(1), any())).thenReturn(null);
        assertEquals(
                "sem face cadastrada",
                service.learnSample(1, list(unit(0, 0.1))).reason());
    }

    @Test
    void farFromTheRegistrationIsRefused() {
        String json = FaceUtils.toJson(List.of(unit(0, 0)));
        when(dao.enrolledFace(eq(1), any())).thenReturn(new FaceDAO.FaceRow("1", json, 1));
        FaceLearnResultDTO r = service.learnSample(1, list(unit(5, 0)));
        assertFalse(r.saved());
        assertEquals("longe das amostras do cadastro", r.reason());
        verify(dao, never()).updateDescriptor(anyString(), anyString());
    }

    @Test
    void closeSampleIsLearned() {
        String json = FaceUtils.toJson(List.of(unit(0, 0)));
        when(dao.enrolledFace(eq(1), any())).thenReturn(new FaceDAO.FaceRow("1", json, 1));
        when(dao.othersFaces(anyInt(), any())).thenReturn(List.of());
        FaceLearnResultDTO r = service.learnSample(1, list(unit(0, 0.2)));
        assertTrue(r.saved());
        assertEquals(2, r.samples());
        assertEquals(1, r.registrationSamples());
        assertEquals(1, r.learnedSamples());
        verify(dao).updateDescriptor(eq("1"), anyString());
    }

    @Test
    void storedTextIsTheLegacyJsonStringify() {
        // the stored text: shortest digits, no exponent from 1e-6 up, 0 as "0", 6 decimals half up on the binary value
        double[] d = {0.000123, 0, -0.5, 1, 0.1234565, Double.NaN};
        assertEquals("[[0.000123,0,-0.5,1,0.1234565,null]]", FaceUtils.toJson(List.<double[]>of(d)));
        assertEquals(0.000123, FaceUtils.round6(0.0001234));
        assertEquals(0.123456, FaceUtils.round6(0.1234565)); // 0.1234565 is 0.12345649999... in binary
        assertEquals(-0.5, FaceUtils.round6(-0.5));
        assertEquals("[]", FaceUtils.toJson(List.of()));
        // golden (review item 13): the stored text of exponents, negative zero and infinity never changes
        double[] e = {1e-7, 1e21, -0.0, 0.1 + 0.2, 1.5e-6, 123456.789, Double.POSITIVE_INFINITY};
        assertEquals(
                "[[1e-7,1e+21,0,0.30000000000000004,0.0000015,123456.789,null]]",
                FaceUtils.toJson(List.<double[]>of(e)));
    }

    @Test
    void learnedSampleIsStoredWithSixDecimalsInTheLegacyText() {
        String json = FaceUtils.toJson(List.of(unit(0, 0)));
        assertTrue(json.startsWith("[[1,0,0,"), json);
        when(dao.enrolledFace(eq(1), any())).thenReturn(new FaceDAO.FaceRow("1", json, 1));
        when(dao.othersFaces(anyInt(), any())).thenReturn(List.of());
        double[] sample = unit(0, 0.2000004);
        assertTrue(service.learnSample(1, list(sample)).saved());
        verify(dao)
                .updateDescriptor(
                        eq("1"),
                        org.mockito.ArgumentMatchers.startsWith(json.substring(0, json.length() - 1) + ",[1,0.2,0,"));
    }

    @Test
    void keepsTheRegistrationAndTheLast20Learned() {
        List<double[]> current = new ArrayList<>();
        for (int i = 0; i < 23; i++) current.add(unit(i, 0));
        List<double[]> kept = FaceService.keep(current, 2, unit(100, 0));
        assertEquals(22, kept.size());
        assertEquals(current.get(0), kept.get(0));
        assertEquals(current.get(1), kept.get(1));
        assertEquals(100, indexOfOne(kept.get(21)));
        assertEquals(1, FaceService.registrationCount(null, 5));
        assertEquals(5, FaceService.registrationCount(9, 5));
    }

    private static int indexOfOne(double[] d) {
        for (int i = 0; i < d.length; i++) if (d[i] == 1) return i;
        return -1;
    }

    private static <T> T any() {
        return org.mockito.ArgumentMatchers.any();
    }
}
