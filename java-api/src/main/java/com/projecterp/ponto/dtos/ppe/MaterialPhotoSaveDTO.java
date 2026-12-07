package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.constraints.Size;

/**
 * the photo of a material: the link of the equipment PHOTO on ConsultaCA, or an image sent by the screen
 *
 * @param dataUrl "data:image/(jpeg|png|webp);base64,..."
 * @param camera taken with the camera (otherwise a file)
 */
public record MaterialPhotoSaveDTO(
        @Size(max = 2000, message = "Link inválido.") String url,
        @Size(max = 6000000, message = "Imagem vazia ou grande demais (máx. 4 MB).") String dataUrl,
        Boolean camera) {}
