package co.brandon.bolsatrabajo.moderation.api;

import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.common.web.SortWhitelist;
import co.brandon.bolsatrabajo.moderation.application.ReportContactService;
import co.brandon.bolsatrabajo.moderation.application.ReportService;
import co.brandon.bolsatrabajo.moderation.dto.ReportContactResponse;
import co.brandon.bolsatrabajo.moderation.dto.ModerationQueueItem;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminReportQueueController {
    private final ReportService reports;
    private final ReportContactService contacts;

    public AdminReportQueueController(ReportService reports, ReportContactService contacts) {
        this.reports = reports;
        this.contacts = contacts;
    }

    /** La cola tiene un orden fijo (el objetivo que más lleva esperando primero): no admite {@code sort}. */
    @GetMapping("/queue")
    public ApiResponse<PageResponse<ModerationQueueItem>> queue(Pageable pageable) {
        SortWhitelist.require(pageable, Set.of());
        return ApiResponse.ok(PageResponse.of(
                reports.reviewQueue(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()))));
    }

    /**
     * El teléfono de la cuenta del reporte. Cada apertura queda registrada en el historial de moderación, por eso es
     * un {@code GET} con efecto de auditoría, como {@code GET /offers/{offerId}/contact}.
     */
    @GetMapping("/{id}/contact")
    public ApiResponse<ReportContactResponse> contact(Authentication authentication, @PathVariable long id) {
        return ApiResponse.ok(contacts.contact(authentication.getName(), id));
    }
}
