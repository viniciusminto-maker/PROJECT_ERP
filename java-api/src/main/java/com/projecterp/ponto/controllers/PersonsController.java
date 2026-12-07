package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_WRITE;

import com.projecterp.ponto.dtos.common.FaceRemovedDTO;
import com.projecterp.ponto.dtos.persons.CpfLinksDTO;
import com.projecterp.ponto.dtos.persons.FaceSaveDTO;
import com.projecterp.ponto.dtos.persons.FaceSaveResultDTO;
import com.projecterp.ponto.dtos.persons.PersonDetailDTO;
import com.projecterp.ponto.dtos.persons.PersonPageDTO;
import com.projecterp.ponto.dtos.persons.PersonPhotoDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveResultDTO;
import com.projecterp.ponto.dtos.persons.PersonSearchResultDTO;
import com.projecterp.ponto.dtos.persons.PersonSuggestionsDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.persons.PersonFacesService;
import com.projecterp.ponto.services.persons.PersonsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Registrations -> Persons: list, edit form, defaults of a new person, the other records of a CPF, create/save, face
 * photo (image, save, remove) and the search by badge or CPF. Contract old -> new: docs/contrato/persons.md.
 */
@RestController
@RequestMapping("/api/persons")
@Log4j2
@RequiredArgsConstructor
public class PersonsController {
    private final PersonsService personsService;
    private final PersonFacesService facesService;

    @Operation(summary = "Person list: filters, sort and text search by similarity")
    @GetMapping
    @Secured(ROLE_PERSONS_READ)
    public PersonPageDTO list(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "pageSize", required = false) Integer pageSize,
            @RequestParam(name = "q", required = false) @Size(max = 300, message = "Busca grande demais.") String q,
            @RequestParam(name = "status", defaultValue = "all")
                    @Pattern(regexp = "all|active|dismissed", message = "Situação inválida.")
                    String status,
            @RequestParam(name = "face", required = false)
                    @Pattern(regexp = "with|without", message = "Filtro de rosto inválido.")
                    String face,
            @RequestParam(name = "sort", required = false) @Size(max = 30, message = "Ordem inválida.") String sort,
            @RequestParam(name = "dir", defaultValue = "asc")
                    @Pattern(regexp = "(?i)asc|desc", message = "Direção inválida.")
                    String dir) {
        return personsService.list(
                new PersonsService.ListQuery(page, pageSize, q, status, face, sort, dir), Credentials.current());
    }

    @Operation(summary = "A person for the edit form")
    @GetMapping("/{id:\\d+}")
    @Secured(ROLE_PERSONS_READ)
    public PersonDetailDTO getById(@PathVariable("id") int id) {
        return personsService.detail(id, Credentials.current());
    }

    @Operation(summary = "Defaults of a new person (most used codes, next free badge)")
    @GetMapping("/suggestions")
    @Secured(ROLE_PERSONS_READ)
    public PersonSuggestionsDTO suggestions() {
        return personsService.suggestions(Credentials.current());
    }

    @Operation(summary = "The other active records of a CPF and the double-link numbers")
    @GetMapping("/cpfLinks")
    @Secured(ROLE_PERSONS_READ)
    public CpfLinksDTO cpfLinks(
            @RequestParam(name = "cpf", defaultValue = "") @Size(max = 40, message = "CPF inválido.") String cpf,
            @RequestParam(name = "personId", required = false) Integer personId) {
        return personsService.cpfLinks(cpf, personId, Credentials.current());
    }

    @Operation(summary = "Creates a person")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_PERSONS_WRITE)
    public PersonSaveResultDTO create(@RequestBody @Valid PersonSaveDTO body) {
        return personsService.create(body, Credentials.current());
    }

    @Operation(summary = "Saves a person (the schedule changes through the workday)")
    @PutMapping("/{id:\\d+}")
    @Secured(ROLE_PERSONS_WRITE)
    public PersonSaveResultDTO update(@PathVariable("id") int id, @RequestBody @Valid PersonSaveDTO body) {
        return personsService.update(id, body, Credentials.current());
    }

    @Operation(summary = "The face photo (jpeg, png or webp), at most w pixels wide")
    @GetMapping("/{id:\\d+}/image")
    @Secured(ROLE_PERSONS_READ)
    public ResponseEntity<byte[]> image(
            @PathVariable("id") int id,
            @RequestParam(name = "format", defaultValue = "jpeg") @Size(max = 10, message = "Formato inválido.")
                    String format,
            @RequestParam(name = "w", required = false) Integer width) {
        PersonPhotoDTO photo = facesService.image(id, format, width, Credentials.current());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.mediaType()))
                .header("Cache-Control", "private, max-age=300") // face photo: only the browser of who asked
                .body(photo.bytes());
    }

    @Operation(summary = "Saves the face photo and its descriptors")
    @PostMapping("/{id:\\d+}/face")
    @Secured(ROLE_PERSONS_WRITE)
    public FaceSaveResultDTO saveFace(@PathVariable("id") int id, @RequestBody @Valid FaceSaveDTO body) {
        return facesService.save(
                id,
                body.imageBase64(),
                body.descriptors(),
                body.descriptor(),
                Boolean.TRUE.equals(body.force()),
                Credentials.current());
    }

    @Operation(summary = "Removes the face photo and descriptors")
    @DeleteMapping("/{id:\\d+}/face")
    @Secured(ROLE_PERSONS_WRITE)
    public FaceRemovedDTO removeFace(@PathVariable("id") int id) {
        return facesService.remove(id, Credentials.current());
    }

    @Operation(summary = "A person by badge or CPF")
    @GetMapping("/search")
    @Secured(ROLE_PERSONS_READ)
    public PersonSearchResultDTO search(
            @RequestParam(name = "badge", required = false) @Size(max = 40, message = "Crachá inválido.") String badge,
            @RequestParam(name = "cpf", required = false) @Size(max = 40, message = "CPF inválido.") String cpf) {
        return personsService.search(badge, cpf, Credentials.current());
    }
}
