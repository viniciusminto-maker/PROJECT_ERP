package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMovementType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * a new movement (it starts pending and is completed with the face or the password); type is required (422 "Tipo
 * de movimento inválido." from the service: the manager app turns a missing type into DELIVERY)
 *
 * @param personId employee; the carrier in a TRANSFER, the one responsible in a DISPOSAL
 * @param warehouse origin warehouse (default 1)
 * @param destinationWarehouse TRANSFER only
 * @param offlineId id given by the app offline (a resend answers the same movement)
 * @param happenedAt real time of an operation made offline (devices only, ISO-8601)
 * @param fromEmployee DISPOSAL only: the item is WITH the employee (personId), who discards it (worn out, damaged):
 *     the warehouse stock does not change and the item leaves the employee's possession; default false
 */
public record MovementCreateDTO(
        PpeMovementType type,
        Integer personId,
        @Size(max = 200, message = "Almoxarifado inválido.") String warehouse,
        @Size(max = 200, message = "Almoxarifado de destino inválido.") String destinationWarehouse,
        Integer reasonId,
        @Valid @Size(max = 1000, message = "Itens demais.") List<MovementItemInputDTO> items,
        @Size(max = 200, message = "Identificador inválido.") String offlineId,
        @Size(max = 5000, message = "Observação grande demais.") String notes,
        @Size(max = 60, message = "Data e hora inválidas.") String happenedAt,
        Boolean fromEmployee) {

    public List<MovementItemInputDTO> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }

    /** a DISPOSAL of an item that is with the employee (false for any other type) */
    public boolean disposalFromEmployee() {
        return type == PpeMovementType.DISPOSAL && Boolean.TRUE.equals(fromEmployee);
    }

    public MovementCreateDTO withType(PpeMovementType newType) {
        return new MovementCreateDTO(
                newType,
                personId,
                warehouse,
                destinationWarehouse,
                reasonId,
                items,
                offlineId,
                notes,
                happenedAt,
                fromEmployee);
    }

    public MovementCreateDTO withPerson(Integer newPersonId) {
        return new MovementCreateDTO(
                type,
                newPersonId,
                warehouse,
                destinationWarehouse,
                reasonId,
                items,
                offlineId,
                notes,
                happenedAt,
                fromEmployee);
    }
}
