package com.projecterp.ponto.dtos.clocking;

import com.projecterp.ponto.dtos.fiscal.ReceiptDataDTO;

/*
 * Answer of POST /api/clocking/register (old ok, ponto, pessoa{pk,nome}, aviso, nr1, comprovante).
 *
 * @param warning text for the screen (punch saved but outside the REP-P AFD, or a repeated punch), null when none
 * @param receipt items of the receipt (art. 79) of a REP-P punch, null outside the REP-P
 */
public record PunchResultDTO(
        RawPunchDTO punch, Employee employee, String warning, Nr1ReadingDTO nr1, ReceiptDataDTO receipt) {

    public record Employee(Integer employeeId, String name) {}
}
