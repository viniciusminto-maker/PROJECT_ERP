package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * completion of a movement: face (photo + descriptor) or the password of the warehouse login; for a transfer in
 * transit it confirms the arrival
 *
 * @param warehouse the stock a pending delivery leaves from (chosen at delivery time)
 * @param mode "password" to confirm with the password of the logged warehouse user; otherwise the face
 * @param passwordCheckedOffline the warehouse password was checked by the app offline (warehouse login only)
 * @param photo "data:image/jpeg;base64,..." of the person now
 * @param signature "data:image/png;base64,..." drawn by the person
 * @param itemPhoto "data:image/jpeg;base64,..." of the item
 * @param faceDescriptor the 128 numbers of the face read in the photo
 */
public record MovementCompleteDTO(
        @Size(max = 200, message = "Almoxarifado inválido.") String warehouse,
        @Size(max = 20, message = "Modo inválido.") String mode,
        @Size(max = 500, message = "Senha inválida.") String password,
        Boolean passwordCheckedOffline,
        @Size(max = 6000000, message = "Foto grande demais.") String photo,
        @Size(max = 3000000, message = "Assinatura grande demais.") String signature,
        @Size(max = 6000000, message = "Foto do item grande demais.") String itemPhoto,
        @Size(max = 1000, message = "Descritor inválido.") List<Double> faceDescriptor,
        @Valid GeoDTO geo,
        @Size(max = 200, message = "Identificador inválido.") String offlineId,
        @Size(max = 60, message = "Data e hora inválidas.") String happenedAt) {

    public static final String PASSWORD_MODE = "password";

    public boolean byPassword() {
        return PASSWORD_MODE.equals(mode);
    }

    /** the same completion without the password mode (the manager app confirms with the face) */
    public MovementCompleteDTO faceOnly() {
        return new MovementCompleteDTO(
                warehouse,
                null,
                null,
                passwordCheckedOffline,
                photo,
                signature,
                itemPhoto,
                faceDescriptor,
                geo,
                offlineId,
                happenedAt);
    }
}
