package com.projecterp.ponto.dtos.fiscal;

import java.util.List;

/*
 * A fiscal file (AEJ or AFD). Old fields: nome, conteudo, avisos, registros, marcacoes, nsrIni, nsrFim, ignoradas,
 * arquivoBase64, assinatura, nomeAssinatura.
 *
 * @param fileBase64 the exact bytes to save (AFD in ISO-8859-1; null on the AEJ, saved as UTF-8 text)
 * @param signature detached CAdES .p7s of those bytes, base64; null without a certificate (a warning says so)
 */
public record FiscalFileDTO(
        String fileName,
        String content,
        List<String> warnings,
        int records,
        Integer punches,
        Long firstNsr,
        Long lastNsr,
        Integer ignored,
        String fileBase64,
        String signature,
        String signatureFileName) {}
