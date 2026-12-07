package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DOCUMENTS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_DOCUMENTS_WRITE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.documents.BatchFileDTO;
import com.projecterp.ponto.dtos.documents.BatchRequestDTO;
import com.projecterp.ponto.dtos.documents.ConvertRequestDTO;
import com.projecterp.ponto.dtos.documents.ConvertResultDTO;
import com.projecterp.ponto.dtos.documents.DocumentDeleteDTO;
import com.projecterp.ponto.dtos.documents.DocumentDetailDTO;
import com.projecterp.ponto.dtos.documents.DocumentFileDTO;
import com.projecterp.ponto.dtos.documents.DocumentFiltersDTO;
import com.projecterp.ponto.dtos.documents.DocumentPersonDTO;
import com.projecterp.ponto.dtos.documents.DocumentSearchFilterDTO;
import com.projecterp.ponto.dtos.documents.DocumentSearchResultDTO;
import com.projecterp.ponto.dtos.documents.DocumentSummaryDTO;
import com.projecterp.ponto.dtos.documents.DocumentsPanelDTO;
import com.projecterp.ponto.dtos.documents.PublishRequestDTO;
import com.projecterp.ponto.dtos.documents.PublishResultDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.documents.DocumentBatchService;
import com.projecterp.ponto.services.documents.DocumentsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Documents for the employees to sign (panel): publish (Word, PDF, image or HTML), lists, dashboard, a document and its
 * copies, archive, delete, the original, the photo/signature/signed file of a copy, search and the ZIP of many copies.
 * The app side is AppDocumentsController. Contract old -> new: docs/contrato/documents.md.
 */
@RestController
@RequestMapping("/api/documents")
@Log4j2
@RequiredArgsConstructor
public class DocumentsController {
    private final DocumentsService documentsService;
    private final DocumentBatchService batchService;

    @Operation(summary = "Preview of a file on the publish screen (Word/HTML -> HTML; image -> one-page PDF)")
    @PostMapping("/convert")
    @Secured(ROLE_DOCUMENTS_WRITE)
    public ConvertResultDTO convert(@RequestBody @Valid ConvertRequestDTO body) {
        return documentsService.convert(body);
    }

    @Operation(summary = "Publishes a document for the chosen employees to sign in the app")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_DOCUMENTS_WRITE)
    public PublishResultDTO publish(@RequestBody @Valid PublishRequestDTO body) {
        return documentsService.publish(body, Credentials.current());
    }

    @Operation(summary = "Active employees that can receive a document")
    @GetMapping("/persons")
    @Secured(ROLE_DOCUMENTS_READ)
    public List<DocumentPersonDTO> persons() {
        return documentsService.persons(Credentials.current());
    }

    @Operation(summary = "The last 500 published documents with their signature counts")
    @GetMapping
    @Secured(ROLE_DOCUMENTS_READ)
    public List<DocumentSummaryDTO> list() {
        return documentsService.list(Credentials.current());
    }

    @Operation(summary = "Documents dashboard")
    @GetMapping("/panel")
    @Secured(ROLE_DOCUMENTS_READ)
    public DocumentsPanelDTO panel() {
        return documentsService.panel(Credentials.current());
    }

    @Operation(summary = "A document and the copies of the employees")
    @GetMapping("/{id:\\d+}")
    @Secured(ROLE_DOCUMENTS_READ)
    public DocumentDetailDTO getById(@PathVariable("id") int id) {
        return documentsService.detail(id, Credentials.current());
    }

    @Operation(summary = "Archives a document (leaves the lists and the app; nothing is deleted)")
    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Secured(ROLE_DOCUMENTS_WRITE)
    public void archive(@PathVariable("id") int id) {
        documentsService.archive(id, Credentials.current());
    }

    @Operation(summary = "Deletes for good a document nobody signed (the title goes only to the change log)")
    @PostMapping("/{id:\\d+}/delete")
    @Secured(ROLE_DOCUMENTS_WRITE)
    public MessageDTO delete(@PathVariable("id") int id, @RequestBody(required = false) @Valid DocumentDeleteDTO body) {
        return documentsService.delete(id, Credentials.current());
    }

    @Operation(summary = "The original file (PDF, or the HTML page)")
    @GetMapping("/{id:\\d+}/original")
    @Secured(ROLE_DOCUMENTS_READ)
    public ResponseEntity<byte[]> original(@PathVariable("id") int id) {
        return file(documentsService.original(id, Credentials.current()), false);
    }

    @Operation(summary = "Photo (JPEG), signature (PNG) or the signed file of an employee's copy")
    @GetMapping("/signatures/{signatureId:\\d+}/{item:photo|signature|file}")
    @Secured(ROLE_DOCUMENTS_READ)
    public ResponseEntity<byte[]> signatureItem(
            @PathVariable("signatureId") int signatureId,
            @PathVariable("item") String item,
            @RequestParam(name = "download", defaultValue = "false") boolean download) {
        DocumentFileDTO f = documentsService.signatureItem(signatureId, item, Credentials.current());
        return file(f, download && "file".equals(item));
    }

    @Operation(summary = "Filter options: companies, departments and job titles that appear in the documents")
    @GetMapping("/filters")
    @Secured(ROLE_DOCUMENTS_READ)
    public DocumentFiltersDTO filters() {
        return documentsService.filters(Credentials.current());
    }

    @Operation(summary = "Search of the employees' copies (up to 3000)")
    @GetMapping("/search")
    @Secured(ROLE_DOCUMENTS_READ)
    public DocumentSearchResultDTO search(@Valid @ModelAttribute DocumentSearchFilterDTO filter) {
        return documentsService.search(filter, Credentials.current());
    }

    @Operation(summary = "ZIP of the copies: Company / Employee (badge) / document + indice.csv")
    @PostMapping("/batch")
    @Secured(ROLE_DOCUMENTS_READ)
    public ResponseEntity<byte[]> batch(@RequestBody @Valid BatchRequestDTO body) {
        BatchFileDTO zip = batchService.batch(body, Credentials.current());
        return FileResponses.headers("application/zip", "attachment", zip.fileName(), null)
                .header("X-Files", String.valueOf(zip.files()))
                .header("X-Skipped", String.valueOf(zip.skipped()))
                .body(zip.zip());
    }

    private static ResponseEntity<byte[]> file(DocumentFileDTO f, boolean attachment) {
        return FileResponses.headers(f.contentType(), attachment ? "attachment" : null, f.fileName(), null)
                .body(f.body());
    }
}
