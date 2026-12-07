package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/** create (id empty) or update of a profile: the lists sent replace the profile's materials and job titles */
public record ProfileSaveDTO(
        Integer id,
        @Size(max = 200, message = "Código grande demais.") String code,
        @Size(max = 1000, message = "Descrição grande demais.") String description,
        Boolean active,
        @Valid @Size(max = 1000, message = "Materiais demais num perfil.") List<ProfileMaterialInputDTO> materials,
        @Size(max = 1000, message = "Cargos demais num perfil.") List<Integer> jobTitleIds) {

    public List<ProfileMaterialInputDTO> materialsOrEmpty() {
        return materials == null ? List.of() : materials;
    }

    public List<Integer> jobTitleIdsOrEmpty() {
        return jobTitleIds == null ? List.of() : jobTitleIds;
    }
}
