package com.projecterp.ponto.dtos.closure;

import java.util.List;

/*
 * What the closure published to sign in the app (internal, between the closure and the documents module; old
 * { espelhos, anexos, erros }).
 */
public record PublicationResultDTO(int timeCards, int attachments, List<String> errors) {}
