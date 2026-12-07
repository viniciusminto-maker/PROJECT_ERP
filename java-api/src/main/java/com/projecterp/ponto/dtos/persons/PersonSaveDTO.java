package com.projecterp.ponto.dtos.persons;

import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * create/update of a person. Codes of the linked registrations as text or number; dates yyyy-mm-dd or dd/mm/yyyy;
 * monthlyHours in hours (>= 1000 = minutes; comma accepted); category 0 monthly, 1 hourly, 2 intern, 3 teacher. On
 * update the schedule is not changed (it changes through the workday, from a date on).
 */
public record PersonSaveDTO(
        @Size(max = 300, message = "Nome grande demais.") String name,
        @Size(max = 40, message = "Crachá muito longo (máximo 18 dígitos).") String badge,
        @Size(max = 40, message = "Código da folha grande demais.") String payrollCode,
        @Size(max = 40, message = "PIS inválido.") String pis,
        @Size(max = 20, message = "Código inválido.") String companyCode,
        @Size(max = 20, message = "Código inválido.") String departmentCode,
        @Size(max = 20, message = "Código inválido.") String costCenterCode,
        @Size(max = 20, message = "Código inválido.") String jobTitleCode,
        @Size(max = 20, message = "Código inválido.") String scheduleCode,
        @Size(max = 20, message = "Código inválido.") String parameterCode,
        @Size(max = 20, message = "Código inválido.") String calendarCode,
        @Size(max = 20, message = "Código inválido.") String lateToleranceCode,
        @Size(max = 20, message = "Código inválido.") String overtimeToleranceCode,
        @Size(max = 20, message = "Código inválido.") String locationCode,
        @Size(max = 30, message = "Data inválida.") String admissionDate,
        BigDecimal salary,
        Integer category,
        @Size(max = 20, message = "Base mensal inválida.") String monthlyHours,
        @Size(max = 30, message = "Data inválida.") String birthDate,
        @Size(max = 40, message = "CPF inválido.") String cpf,
        Integer linkNumber,
        @Size(max = 5, message = "Sexo inválido.") String sex,
        @Size(max = 10, message = "DDD inválido.") String phoneAreaCode,
        @Size(max = 40, message = "Telefone inválido.") String phone,
        @Size(max = 10, message = "DDD inválido.") String mobileAreaCode,
        @Size(max = 40, message = "Celular inválido.") String mobile,
        @Size(max = 300, message = "E-mail grande demais.") String email,
        Boolean unhealthy,
        Boolean hazardous,
        Boolean dualLink) {}
