package co.brandon.bolsatrabajo.moderation.api;

import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.common.web.SortWhitelist;
import co.brandon.bolsatrabajo.moderation.application.ReportService;
import co.brandon.bolsatrabajo.moderation.dto.ModerationQueueItem;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminReportQueueController {
    private final ReportService reports;

    public AdminReportQueueController(ReportService reports) {
        this.reports = reports;
    }

    /** La cola tiene un orden fijo (el objetivo que más lleva esperando primero): no admite {@code sort}. */
    @GetMapping("/queue")
    public ApiResponse<PageResponse<ModerationQueueItem>> queue(Pageable pageable) {
        SortWhitelist.require(pageable, Set.of());
        return ApiResponse.ok(PageResponse.of(
                reports.reviewQueue(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()))));
    }
}
