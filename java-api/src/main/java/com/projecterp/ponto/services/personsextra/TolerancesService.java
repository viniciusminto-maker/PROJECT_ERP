package com.projecterp.ponto.services.personsextra;

import com.projecterp.ponto.dao.personsextra.TolerancesDAO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceSaveDTO;
import com.projecterp.ponto.enums.ToleranceType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Late and overtime tolerances (Registrations -> Tolerances): list and save (create without id, update with id). They
 * belong to the whole tenant (no company), as before.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TolerancesService {
    /** the description is kept with up to this many characters */
    static final int DESCRIPTION_MAX = 100;

    private final TolerancesDAO tolerances;

    /** late or overtime, from the path value; 404 for anything else */
    public static ToleranceType type(String path) {
        return ToleranceType.fromPath(path).orElseThrow(() -> new NotFoundException("Tipo de tolerância inválido."));
    }

    @Transactional(readOnly = true)
    public List<ToleranceDTO> list(ToleranceType type) {
        return tolerances.list(type).stream()
                .map(t -> new ToleranceDTO(
                        t.id(),
                        t.code(),
                        t.description(),
                        t.minutes().get(0),
                        t.deducts().get(0),
                        t.minutes().get(1),
                        t.deducts().get(1),
                        t.minutes().get(2),
                        t.deducts().get(2),
                        t.minutes().get(3),
                        t.deducts().get(3)))
                .toList();
    }

    @Transactional
    public SaveResultDTO save(ToleranceType type, ToleranceSaveDTO body, CredentialsDTO who) {
        String description = body.description().trim();
        description = description.substring(0, Math.min(description.length(), DESCRIPTION_MAX));
        int excludeId = body.id() == null ? 0 : body.id();
        if (tolerances.codeTaken(type, body.code(), excludeId))
            throw new BusinessException("Já existe uma tolerância com o código " + body.code() + ".");
        if (body.minutes().stream().allMatch(Objects::isNull))
            throw new BusinessException("Informe pelo menos uma tolerância (entrada, intervalo, saída ou diária).");
        var values =
                new TolerancesDAO.ToleranceRow(body.id(), body.code(), description, body.minutes(), body.deducts());
        Integer id;
        if (body.id() != null) {
            tolerances.update(type, body.id(), values);
            id = body.id();
        } else id = tolerances.insert(type, values);
        log.info("Tolerance {} ({}) saved by {}", id, type, who.login());
        return new SaveResultDTO(id, "Tolerância salva. Vale para todos que usam essa tolerância.");
    }
}
