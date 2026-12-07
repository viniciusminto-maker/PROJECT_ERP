package com.projecterp.ponto.dtos.maintenance;

/**
 * the filters of the maintenance selection (as the Saturno): null = not filtered; status active (default), dismissed or
 * all; query = part of the name (accents ignored), badge or payroll code; batchId = the persons of a saved batch
 */
public record MaintenancePersonFilterDTO(
        Integer companyId,
        Integer departmentId,
        Integer jobTitleId,
        Integer costCenterId,
        Integer scheduleId,
        Integer rosterId,
        Integer parameterId,
        String status,
        String query,
        Integer batchId) {}
