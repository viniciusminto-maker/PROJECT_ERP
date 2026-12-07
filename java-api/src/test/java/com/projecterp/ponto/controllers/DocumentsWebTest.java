package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.documents.AppDocumentsDTO;
import com.projecterp.ponto.dtos.documents.BatchFileDTO;
import com.projecterp.ponto.dtos.documents.DocumentFileDTO;
import com.projecterp.ponto.dtos.documents.PublishResultDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.documents.AppDocumentsService;
import com.projecterp.ponto.services.documents.DocumentBatchService;
import com.projecterp.ponto.services.documents.DocumentsService;
import com.projecterp.ponto.utils.Roles;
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

/* Documents through the whole Spring context without a database: roles, device routes, binary answers, errors. */
@SpringBootTest
@AutoConfigureMockMvc
class DocumentsWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    DocumentsService documentsService;

    @MockitoBean
    DocumentBatchService batchService;

    @MockitoBean
    AppDocumentsService appDocumentsService;

    private static Authentication as(Set<String> roles, boolean device) {
        CredentialsDTO c = new CredentialsDTO(
                1L,
                1L,
                device ? "device:x" : "rh",
                "acme",
                "project_erp_new",
                null,
                false,
                device,
                device ? 3L : null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication panelUser() {
        return as(Roles.forPanelUser(false, false), false);
    }

    private static Authentication device() {
        return as(Roles.forDevice(false), true);
    }

    @Test
    void publishAnswers201() throws Exception {
        when(documentsService.publish(any(), any())).thenReturn(new PublishResultDTO(5, 2, "ok"));
        mvc.perform(post("/api/documents")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Termo\",\"personIds\":[1,2],\"html\":\"<p>x</p>\","
                                + "\"position\":{\"html\":\"marker\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipientCount").value(2));
    }

    @Test
    void invalidPositionAnswers400() throws Exception {
        mvc.perform(post("/api/documents")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Termo\",\"position\":{\"html\":\"marcador\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"))
                .andExpect(jsonPath("$.errors['position.html']").value("Posição inválida."));
    }

    @Test
    void deviceCannotReachThePanelRoutes() throws Exception {
        mvc.perform(get("/api/documents").with(authentication(device())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void panelUserCannotReachTheAppRoutes() throws Exception {
        mvc.perform(get("/api/app/documents?personId=5").with(authentication(panelUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void deviceListsTheEmployeesDocuments() throws Exception {
        when(appDocumentsService.list(eq(5), any())).thenReturn(new AppDocumentsDTO(List.of(), 0));
        mvc.perform(get("/api/app/documents?personId=5").with(authentication(device())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingCount").value(0));
    }

    @Test
    void appWithoutThePersonAnswers400() throws Exception {
        mvc.perform(get("/api/app/documents").with(authentication(device())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
    }

    @Test
    void signedFileDownloads() throws Exception {
        when(documentsService.signatureItem(eq(9), eq("file"), any()))
                .thenReturn(new DocumentFileDTO("application/pdf", "Termo_ANA.pdf", new byte[] {37, 80, 68, 70}));
        mvc.perform(get("/api/documents/signatures/9/file?download=true").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(content().bytes(new byte[] {37, 80, 68, 70}));
    }

    @Test
    void batchSendsTheZipAndTheCounts() throws Exception {
        when(batchService.batch(any(), any()))
                .thenReturn(new BatchFileDTO("documentos_x.zip", new byte[] {80, 75}, 3, 1));
        mvc.perform(post("/api/documents/batch")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureIds\":[1,2,3,4]}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Files", "3"))
                .andExpect(header().string("X-Skipped", "1"));
    }

    @Test
    void archiveAnswers204AndRulesAnswer422() throws Exception {
        mvc.perform(delete("/api/documents/4").with(authentication(panelUser())))
                .andExpect(status().isNoContent());
        when(documentsService.delete(anyInt(), any()))
                .thenThrow(new BusinessException("Este documento já tem 1 assinatura(s)"));
        mvc.perform(post("/api/documents/4/delete").with(authentication(panelUser())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }
}
