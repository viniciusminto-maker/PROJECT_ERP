package com.projecterp.ponto.dtos.face;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Result of learning a face sample (a punch recognized with 75%+ or a photo checked in a document signature). Not
 * saved: only {@code saved=false} and the reason; saved: the sample counts.
 *
 * @param saved the sample was added to the registration
 * @param reason why it was not saved (amostra inválida, sem face cadastrada, longe das amostras do cadastro, amostra
 *     repetida, parece com outra pessoa)
 * @param samples total samples stored now
 * @param registrationSamples samples from the registration itself
 * @param learnedSamples learned samples kept (at most 20)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FaceLearnResultDTO(
        boolean saved, String reason, Integer samples, Integer registrationSamples, Integer learnedSamples) {

    public static FaceLearnResultDTO refused(String reason) {
        return new FaceLearnResultDTO(false, reason, null, null, null);
    }
}
