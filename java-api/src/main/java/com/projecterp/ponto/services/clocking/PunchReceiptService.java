package com.projecterp.ponto.services.clocking;

import com.projecterp.ponto.dao.clocking.ClockingDAO;
import com.projecterp.ponto.dtos.clocking.EmployeeBriefDTO;
import com.projecterp.ponto.dtos.clocking.ReceiptDTO;
import com.projecterp.ponto.dtos.fiscal.ReceiptDataDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.fiscal.ArpRecordService;
import com.projecterp.ponto.services.fiscal.ReceiptService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The punch receipt for the employee (art. 79/80 of the Portaria 671): items + signed PDF (PAdES), only of the person
 * himself (CPF of the bond = CPF of the punch). A device also needs the code (hash) of the record, which the server
 * gave to the phone that sent the punch: an NSR in sequence does not open a colleague's receipt. Also the list of active
 * employees of the closure screen.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PunchReceiptService {
    static final String NOT_FOUND = "Comprovante não encontrado para este colaborador.";
    static final String NOT_FOUND_DEVICE =
            "Comprovante não encontrado para este colaborador (atualize o app se continuar).";

    private final ClockingDAO clocking;
    private final ArpRecordService arp;
    private final ReceiptService receipts;
    private final CompanyScopeService scope;

    @Transactional(readOnly = true)
    public ReceiptDTO receipt(int employeeId, String serial, String nsr, String hash, CredentialsDTO who) {
        scope.checkPerson(who, employeeId);
        scope.checkEmployeeCredential(who, employeeId);
        ReceiptDataDTO d = data(employeeId, serial, nsr);
        if (d == null
                || !ownCpf(employeeId).equals(ReceiptService.cpf(d))
                || ownCpf(employeeId).isEmpty()) throw new NotFoundException(NOT_FOUND);
        // a record without hash does not open on a device either
        if (who.device() && (d.hash().isEmpty() || !d.hash().equalsIgnoreCase(hash == null ? "" : hash.trim())))
            throw new NotFoundException(NOT_FOUND_DEVICE);
        byte[] pdf = receipts.pdf(d);
        return new ReceiptDTO(
                d, "Comprovante_NSR_" + d.nsr() + ".pdf", Base64.getEncoder().encodeToString(pdf));
    }

    private ReceiptDataDTO data(int employeeId, String serial, String nsr) {
        String s = serial;
        if (s == null || s.isEmpty()) {
            ArpRecordService.Establishment est = arp.establishmentOf(employeeId);
            s = est == null ? "" : est.serial();
        }
        try {
            return receipts.data(s, nsr);
        } catch (RuntimeException e) {
            log.warn("[receipt] {}/{}: {}", s, nsr, ExUtils.formatEx(e));
            return null;
        }
    }

    /** the 11 first digits of the CPF of the employee's registration */
    private String ownCpf(int employeeId) {
        ClockingDAO.PersonRow p = clocking.person(employeeId);
        String cpf = p == null ? "" : p.cpf();
        return cpf.length() > 11 ? cpf.substring(0, 11) : cpf.toLowerCase(Locale.ROOT);
    }

    /** active employees of the caller's companies, by name */
    @Transactional(readOnly = true)
    public List<EmployeeBriefDTO> closureEmployees(CredentialsDTO who) {
        return clocking.activeEmployees(who.companyIds()).stream()
                .map(e -> new EmployeeBriefDTO(e.id(), e.name(), e.badge(), e.payrollCode()))
                .toList();
    }
}
