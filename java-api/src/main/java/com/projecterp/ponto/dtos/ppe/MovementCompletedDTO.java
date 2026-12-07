package com.projecterp.ponto.dtos.ppe;

/**
 * result of a completion
 *
 * @param faceSimilarity percentage with one decimal (null when not compared)
 * @param faceChecked the face matched the registration (null for an arrival or a resend)
 * @param duplicate a resend of the app offline: it was already completed
 */
public record MovementCompletedDTO(Double faceSimilarity, Boolean faceChecked, boolean duplicate, String message) {}
