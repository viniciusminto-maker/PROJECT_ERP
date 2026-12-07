package com.projecterp.ponto.dtos.messages;

import com.projecterp.ponto.enums.MessageMode;
import jakarta.validation.constraints.Size;

/**
 * a new message: text (kept with up to 600 characters), mode (once/always, default always), period aaaa-mm-dd (an
 * invalid date = open) and how many seconds the window stays open in the app (3 to 120, default 10)
 */
public record MessageSaveDTO(
        @Size(max = 5000, message = "Mensagem grande demais.") String text,
        MessageMode mode,
        @Size(max = 30, message = "Data inválida.") String start,
        @Size(max = 30, message = "Data inválida.") String end,
        Integer durationSeconds) {}
