package com.projecterp.ponto.services.persons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.persons.LookupsDAO;
import com.projecterp.ponto.dao.persons.PersonsDAO;
import com.projecterp.ponto.dtos.persons.JustificationDTO;
import com.projecterp.ponto.dtos.persons.JustificationSaveDTO;
import com.projecterp.ponto.dtos.persons.JustificationSavedDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveDTO;
import com.projecterp.ponto.enums.JustificationType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.PersonSearchRanking;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/* The persons rules with the DAOs mocked: form, double link, list, justifications and search ranking. */
class PersonsServiceTest {
    private final PersonsDAO persons = mock(PersonsDAO.class);
    private final LookupsDAO lookups = mock(LookupsDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final PersonFormReader forms = new PersonFormReader(persons, lookups);
    private final PersonsService service = new PersonsService(persons, forms, scope);
    private final CredentialsDTO who = new CredentialsDTO(
            1L, 1L, "rh", "acme", "s", null, false, false, null, Set.of(), Set.of(), "127.0.0.1");

    private static PersonSaveDTO form(
            String name, String badge, String admission, String cpf, Boolean dual, Integer link) {
        return new PersonSaveDTO(
                name,
                badge,
                null,
                null,
                "1",
                "2",
                "3",
                "4",
                "5",
                "6",
                null,
                null,
                null,
                null,
                admission,
                null,
                1,
                "220",
                null,
                cpf,
                link,
                "f",
                "16",
                "33445566",
                "16",
                "999998888",
                "a@b.c",
                true,
                false,
                dual);
    }

    private void allCodesExist() {
        when(lookups.idByCode(any(), anyInt())).thenReturn(10);
    }

    @Test
    void requiredFieldsComeInOneMessage() {
        BusinessException e =
                assertThrows(BusinessException.class, () -> forms.read(form("", "", "x", null, false, null), 0, true));
        assertEquals("Preencha: nome, crachá, admissão.", e.getMessage());
    }

    @Test
    void badgeOfAnotherPersonIs409() {
        when(persons.badgeOwner(1001L, 0)).thenReturn("JOAO");
        ConflictException e = assertThrows(
                ConflictException.class,
                () -> forms.read(form("MARIA", "1001", "2026-02-01", null, false, null), 0, true));
        assertEquals("O crachá 1001 já é de JOAO.", e.getMessage());
    }

    @Test
    void cpfActiveElsewhereAsksForTheDoubleLinkWithTheSuggestedNumber() {
        allCodesExist();
        when(persons.othersWithCpf("12345678909", 0))
                .thenReturn(List.of(new PersonsDAO.CpfOwnerRow(3, "MARIA", 50L, "MATRIZ", false, "12345678909")));
        ConflictException e = assertThrows(
                ConflictException.class,
                () -> forms.read(form("MARIA", "1001", "01/02/2026", "123.456.789-09", false, null), 0, true));
        assertTrue(e.getMessage().startsWith("Este CPF já está cadastrado em: MATRIZ (crachá 50 – MARIA)."));
        assertTrue(e.getMessage()
                .contains("com o nº 2 neste cadastro. Marque também \"Duplo vínculo\" em crachá 50 com o nº 1."));
        assertEquals(Map.of("field", "dualLink", "suggestion", 2), e.getDetails());
    }

    @Test
    void doubleLinkStoresTheNumberBeforeTheCpf() {
        allCodesExist();
        PersonFormReader.PersonForm f =
                forms.read(form("MARIA DA SILVA", "1001", "2026-02-01", "12345678909", true, 2), 0, true);
        assertEquals("212345678909", f.cpf());
        assertEquals("212345678909", f.documents().cpfDigits());
        assertEquals("F", f.documents().sex());
        assertEquals(13200, f.person().monthlyMinutes());
        assertEquals(LocalDate.of(2026, 2, 1), f.person().admission());
        assertEquals("MARIA", f.nickname());
        assertEquals("1001", f.person().payrollCode());
    }

    @Test
    void doubleLinkNeedsANumber() {
        allCodesExist();
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> forms.read(form("MARIA", "1001", "2026-02-01", "12345678909", true, null), 0, true));
        assertEquals("Escolha o número do vínculo (1 a 9).", e.getMessage());
    }

    @Test
    void missingLinkedRegistrationsAreListed() {
        when(lookups.idByCode(any(), anyInt())).thenReturn(null);
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> forms.read(form("MARIA", "1001", "2026-02-01", null, false, null), 0, true));
        assertEquals("Escolha: empresa, departamento, centro de custo, cargo, horário, parâmetro.", e.getMessage());
    }

    @Test
    void valuesLikeBefore() {
        assertEquals(13200, PersonFormReader.monthlyMinutes(""));
        assertEquals(13230, PersonFormReader.monthlyMinutes("220,5"));
        assertEquals(1500, PersonFormReader.monthlyMinutes("1500"));
        assertEquals(12, PersonFormReader.leadingInt("12abc"));
        assertNull(PersonFormReader.leadingInt("abc"));
        assertNull(PersonFormReader.date("2026-02-30"));
        assertEquals(LocalDate.of(2026, 2, 1), PersonFormReader.date("01/02/2026"));
        assertNull(PersonFormReader.pis("000"));
        assertEquals("00000012345", PersonFormReader.padCpf("12345"));
    }

    @Test
    void numberingSuggestsTheFreeNumbers() {
        PersonFormReader.Numbering n = PersonFormReader.numberLinks(List.of(
                new PersonFormReader.LinkEntry(1, "A", 1L, "E", true, "1"),
                new PersonFormReader.LinkEntry(2, "B", 2L, "E", false, "")));
        assertEquals(3, n.suggestion());
        assertEquals(2, n.withoutNumber().get(0).number());
    }

    @Test
    void createSavesDocumentsAndWarnsWithoutCpf() {
        allCodesExist();
        when(persons.insert(any())).thenReturn(42);
        var r = service.create(form("MARIA", "1001", "2026-02-01", null, false, null), who);
        assertEquals(42, r.id());
        assertEquals("Colaborador sem CPF: as batidas dele não saem no AFD até o CPF ser informado.", r.warning());
        verify(persons).insertDocuments(eq(42), any(), eq("MARIA"));
        verify(scope).checkCompanyCode(who, 1);
    }

    private static PersonSaveDTO withBirth(PersonSaveDTO f, String birth) {
        return new PersonSaveDTO(
                f.name(),
                f.badge(),
                f.payrollCode(),
                f.pis(),
                f.companyCode(),
                f.departmentCode(),
                f.costCenterCode(),
                f.jobTitleCode(),
                f.scheduleCode(),
                f.parameterCode(),
                f.calendarCode(),
                f.lateToleranceCode(),
                f.overtimeToleranceCode(),
                f.locationCode(),
                f.admissionDate(),
                f.salary(),
                f.category(),
                f.monthlyHours(),
                birth,
                f.cpf(),
                f.linkNumber(),
                f.sex(),
                f.phoneAreaCode(),
                f.phone(),
                f.mobileAreaCode(),
                f.mobile(),
                f.email(),
                f.unhealthy(),
                f.hazardous(),
                f.dualLink());
    }

    @Test
    void invalidBirthDayIsRefusedInsteadOfErasingTheStoredOne() {
        allCodesExist();
        var base = form("MARIA", "1001", "2026-02-01", null, false, null);
        var e = assertThrows(BusinessException.class, () -> forms.read(withBirth(base, "2000-02-30"), 5, false));
        assertEquals("Data de nascimento inválida.", e.getMessage());
        assertNull(forms.read(withBirth(base, ""), 5, false).documents().birth());
        assertNull(forms.read(withBirth(base, "x"), 5, false).documents().birth());
        assertEquals(
                LocalDate.of(2000, 2, 29),
                forms.read(withBirth(base, "29/02/2000"), 5, false).documents().birth());
    }

    @Test
    void theStoredCompanyIsCheckedAgainstTheScope() {
        allCodesExist();
        when(persons.personExists(5)).thenReturn(true);
        when(persons.insert(any())).thenReturn(42);
        var body = form("MARIA", "1001", "2026-02-01", null, false, null);
        service.update(5, body, who);
        service.create(body, who);
        verify(scope, org.mockito.Mockito.times(2)).checkCompany(who, 10);
    }

    @Test
    void updateOfAMissingPersonIs404() {
        when(persons.personExists(5)).thenReturn(false);
        assertThrows(
                NotFoundException.class, () -> service.update(5, form("M", "1", "2026-01-01", null, false, null), who));
        verify(persons, never()).update(anyInt(), any());
    }

    @Test
    void searchNeedsBadgeOrCpf() {
        assertThrows(
                com.projecterp.ponto.exceptions.InvalidRequestException.class, () -> service.search(" ", "", who));
    }

    @Test
    void nextBadgeSkipsTheUsedOnes() {
        when(persons.highestUsualBadge()).thenReturn(10L);
        when(persons.badgesInUse()).thenReturn(Set.of(10L, 11L, 12L));
        assertEquals(13L, service.nextBadge());
    }

    @Test
    void rankingPrefersTheNameStart() {
        List<Integer> ids = PersonSearchRanking.rank(
                "mar",
                List.of(
                        new PersonSearchRanking.Candidate(1, "ANA MARIA", "1", "1", null),
                        new PersonSearchRanking.Candidate(2, "MARCOS", "2", "2", null),
                        new PersonSearchRanking.Candidate(3, "JOSE", "3", "3", null)));
        assertEquals(List.of(2, 1), ids);
    }

    @Test
    void justificationAlreadyThereIsReturned() {
        LookupsService s = new LookupsService(lookups, mock(AuditDAO.class));
        when(lookups.findJustification(JustificationType.PUNCH, "ESQUECEU"))
                .thenReturn(new JustificationDTO(4, 2, "ESQUECEU"));
        JustificationSavedDTO r = s.createJustification("punch", new JustificationSaveDTO(" esqueceu "), who);
        assertTrue(r.alreadyExisted());
        assertEquals(4, r.id());
        assertThrows(
                BusinessException.class, () -> s.createJustification("allowance", new JustificationSaveDTO("ab"), who));
    }
}
