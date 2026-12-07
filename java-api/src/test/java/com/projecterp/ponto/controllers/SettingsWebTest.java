package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.ai.AiDTO;
import com.projecterp.ponto.dtos.log.LogDTO;
import com.projecterp.ponto.dtos.spreadsheets.SpreadsheetDTO;
import com.projecterp.ponto.exceptions.FeatureDisabledException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.ai.AiAuditService;
import com.projecterp.ponto.services.ai.AiChatService;
import com.projecterp.ponto.services.log.ChangeLogService;
import com.projecterp.ponto.services.spreadsheets.SpreadsheetsService;
import com.projecterp.ponto.utils.Roles;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/*
 * The last group of the legacy router, now Spring MVC (ml-7): the change log, the spreadsheets, the Maya, and what the
 * legacy FrontController used to answer (unknown /api path, the web panel's final 404, CORS and the preflight).
 */
@SpringBootTest
@AutoConfigureMockMvc
class SettingsWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    ChangeLogService changeLogService;

    @MockitoBean
    SpreadsheetsService spreadsheetsService;

    @MockitoBean
    AiChatService chatService;

    @MockitoBean
    AiAuditService auditService;

    private static Authentication as(Set<String> roles, boolean device, List<Integer> companies) {
        CredentialsDTO c = new CredentialsDTO(
                1L,
                1L,
                device ? "device:x" : "rh",
                "acme",
                "project_erp_new",
                companies,
                false,
                device,
                null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication panelUser() {
        return as(Roles.forPanelUser(false, false), false, null);
    }

    private static Authentication master() {
        return as(Roles.forPanelUser(true, false), false, null);
    }

    /* ---------------- change log ---------------- */

    @Test
    void changeLogPageWithTheEnglishFilters() throws Exception {
        when(changeLogService.changes(any(), anyInt(), any()))
                .thenReturn(new LogDTO.ChangePage(1, 2, List.of(), List.of("API_CADASTRO"), List.of("rh")));
        mvc.perform(get("/api/log?from=2026-11-01&to=2026-11-30&module=API_CADASTRO&personId=7&page=2")
                        .with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.modules[0]").value("API_CADASTRO"));
        verify(changeLogService)
                .changes(
                        eq(new LogDTO.ChangeFilter(
                                LocalDate.of(2026, 11, 1),
                                LocalDate.of(2026, 11, 30),
                                "API_CADASTRO",
                                null,
                                null,
                                7,
                                null)),
                        eq(2),
                        any());
    }

    @Test
    void changeLogIsRefusedToARestrictedUser() throws Exception {
        when(changeLogService.system(any(), anyInt(), any()))
                .thenThrow(new ForbiddenException(
                        "O log é da base inteira: só usuários sem restrição de empresa consultam.", "FORBIDDEN"));
        mvc.perform(get("/api/log/system")
                        .with(authentication(as(Roles.forPanelUser(false, false), false, List.of(1)))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/log").with(authentication(as(Roles.forDevice(false), true, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void changeLogCsv() throws Exception {
        when(changeLogService.changesCsv(any(), any()))
                .thenReturn(new LogDTO.CsvFile("log-acme.csv", "﻿quando\r\n".getBytes(StandardCharsets.UTF_8)));
        mvc.perform(get("/api/log/csv").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"log-acme.csv\""));
    }

    /* ---------------- spreadsheets ---------------- */

    @Test
    void spreadsheetsListAndFile() throws Exception {
        when(spreadsheetsService.list(any()))
                .thenReturn(List.of(new SpreadsheetDTO.Item(
                        "persons",
                        "Pessoas",
                        "Cadastros",
                        "Chave",
                        true,
                        List.of(new SpreadsheetDTO.Column("Crachá", true)))));
        mvc.perform(get("/api/spreadsheets").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].key").value("persons"))
                .andExpect(jsonPath("$[0].columns[0].required").value(true));
        when(spreadsheetsService.file(eq("persons"), anyBoolean(), any()))
                .thenReturn(new SpreadsheetDTO.File("modelo-persons.xlsx", new byte[] {'P', 'K'}));
        mvc.perform(get("/api/spreadsheets/persons/template").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"modelo-persons.xlsx\""));
        verify(spreadsheetsService)
                .file("persons", true, (CredentialsDTO) panelUser().getPrincipal());
        mvc.perform(get("/api/spreadsheets/persons/molde").with(authentication(panelUser())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void spreadsheetImport() throws Exception {
        when(spreadsheetsService.importFile(eq("departments"), any(), any()))
                .thenReturn(new SpreadsheetDTO.ImportResult(
                        true, List.of(new SpreadsheetDTO.RowResult(2, "9901", "create", null)), 1, 0, 0, 1, null));
        mvc.perform(post("/api/spreadsheets/departments/import")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"file\":\"QUJD\",\"checkOnly\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkOnly").value(true))
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.rows[0].action").value("create"));
        verify(spreadsheetsService)
                .importFile(eq("departments"), eq(new SpreadsheetDTO.ImportRequest("QUJD", true)), any());
    }

    /* ---------------- Maya ---------------- */

    @Test
    void mayaStatusAndAuditRoles() throws Exception {
        when(chatService.status()).thenReturn(new AiDTO.Status(false, true, "A Maya está desligada neste servidor."));
        mvc.perform(get("/api/ai/status").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disabled").value(true))
                .andExpect(jsonPath("$.ready").value(false));
        mvc.perform(get("/api/ai/audit").with(authentication(panelUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        when(auditService.list()).thenReturn(List.of());
        mvc.perform(get("/api/ai/audit").with(authentication(master()))).andExpect(status().isOk());
    }

    @Test
    void mayaAnswerIsStreamedAsJsonLines() throws Exception {
        AiChatService.Prepared prepared = new AiChatService.Prepared(null, List.of(), "oi", "nenhuma", "site");
        when(chatService.prepare(any(), any())).thenReturn(prepared);
        doAnswer(i -> {
                    OutputStream out = i.getArgument(1);
                    out.write(
                            "{\"type\":\"end\",\"answer\":\"Olá\",\"actions\":[]}\n".getBytes(StandardCharsets.UTF_8));
                    return null;
                })
                .when(chatService)
                .stream(eq(prepared), any());
        MvcResult started = mvc.perform(post("/api/ai/chat")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[{\"role\":\"user\",\"content\":\"oi\"}],\"screen\":\"pessoas\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/x-ndjson;charset=UTF-8"))
                .andExpect(header().doesNotExist("ETag"))
                .andExpect(content().string("{\"type\":\"end\",\"answer\":\"Olá\",\"actions\":[]}\n"));
    }

    @Test
    void mayaOffAnswers503BeforeStreaming() throws Exception {
        when(chatService.prepare(any(), any()))
                .thenThrow(new FeatureDisabledException("A Maya está desligada neste servidor.", "AI_DISABLED"));
        mvc.perform(post("/api/ai/chat")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[]}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_DISABLED"));
    }

    /* ---------------- what the legacy router used to answer ---------------- */

    @Test
    void unknownApiPathAndOtherMethodAnswer404() throws Exception {
        mvc.perform(get("/api/nothingHere").with(authentication(panelUser())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("rota não encontrada"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete("/api/spreadsheets").with(authentication(panelUser())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void panelSideFinal404AndSecurityHeaders() throws Exception {
        mvc.perform(get("/no-such-file.js"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'"))
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Cannot GET /no-such-file.js")));
        mvc.perform(get("/.env")).andExpect(status().isNotFound());
    }

    @Test
    void corsPreflightAndRefusedOrigin() throws Exception {
        mvc.perform(options("/api/spreadsheets")
                        .header("Origin", "http://192.168.0.10:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-csrf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://192.168.0.10:5173"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
        mvc.perform(get("/api/spreadsheets").header("Origin", "https://evil.example.com"))
                .andExpect(status().isForbidden());
        // a single-label host is no longer echoed (it matched any name on the network)
        mvc.perform(options("/api/spreadsheets")
                        .header("Origin", "http://intranet-evil")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }
}
