package co.brandon.bolsatrabajo.moderation.api;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.moderation.application.ReportService;
import co.brandon.bolsatrabajo.moderation.dto.ModerationQueueItem;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminReportQueueController {
    private final ReportService reports;

    public AdminReportQueueController(ReportService reports) { this.reports = reports; }

    @GetMapping("/queue")
    public List<ModerationQueueItem> queue() { return reports.reviewQueue(); }
}
