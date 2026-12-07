package com.projecterp.ponto.services.closure;

import com.projecterp.ponto.dtos.closure.ClosureCloseDTO;
import com.projecterp.ponto.dtos.closure.CompanyRefDTO;
import com.projecterp.ponto.dtos.closure.PublicationResultDTO;
import com.projecterp.ponto.security.CredentialsDTO;
import java.time.LocalDate;
import java.util.List;

/*
 * Publishes the documents of a closed period to sign in the app (time card of each employee + attachments). Implemented
 * by the documents module (services/documents/ClosurePublicationAdapter) so the closure does not depend on it.
 */
public interface ClosurePublisher {
    PublicationResultDTO publish(
            CompanyRefDTO company,
            LocalDate start,
            LocalDate end,
            List<Integer> employeeIds,
            boolean timeCard,
            List<ClosureCloseDTO.Attachment> attachments,
            CredentialsDTO who);
}
