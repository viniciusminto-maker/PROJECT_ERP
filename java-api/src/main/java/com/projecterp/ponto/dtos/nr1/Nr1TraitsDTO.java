package com.projecterp.ponto.dtos.nr1;

/** the facial traits of a reading (relative measures, 3 decimals) */
public record Nr1TraitsDTO(
        Double mouthCurve,
        Double mouthOpening,
        Double eyeOpening,
        Double browGap,
        Double browToEye,
        Double foreheadWrinkle) {}
