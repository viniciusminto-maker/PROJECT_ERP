package com.projecterp.ponto.dtos.events;

import com.projecterp.ponto.enums.InconsistencyKind;
import com.projecterp.ponto.enums.SuggestionKind;
import java.math.BigDecimal;

/**
 * an event (hs_tb_01100) with its nature and summary/payroll event, as the edit screen reads it; suggestionKind and
 * inconsistencyKind are the categories of the event in the punch suggestion and in the collective timesheet (the stored
 * ones, or the description's when not stored: never null)
 */
public record EventDetailDTO(
        Integer id,
        Integer code,
        String description,
        BigDecimal factor,
        boolean hourlyDsr,
        boolean monthlyDsr,
        boolean internDsr,
        boolean teacherDsr,
        boolean mirror,
        String mirrorText,
        boolean web,
        boolean monetary,
        boolean medicalCertificate,
        String category,
        Integer summaryId,
        SuggestionKind suggestionKind,
        InconsistencyKind inconsistencyKind) {}
