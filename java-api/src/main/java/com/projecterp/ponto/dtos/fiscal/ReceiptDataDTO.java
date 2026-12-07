package com.projecterp.ponto.dtos.fiscal;

/*
 * Items of the punch receipt of the REP-P (Portaria MTP 671/2021, art. 79), read from the ARP itself (type 7 of the
 * punch and the types 2 and 5 in force at that NSR). Old fields: titulo, serie, nsr, empregador{nome,doc,cno}, local,
 * trabalhador{nome,cpf}, marcacao, gravacao, inpi, hash, assinado. Dates as "dd/mm/yyyy hh:mm:ss".
 */
public record ReceiptDataDTO(
        String title,
        String serial,
        String nsr,
        Party employer,
        String location,
        Party worker,
        String punchTime,
        String recordedAt,
        String inpi,
        String hash,
        boolean signed) {

    /** employer (name, CNPJ/CPF formatted, CNO/CAEPF) or worker (name, CPF formatted; cno null) */
    public record Party(String name, String doc, String cno) {}
}
