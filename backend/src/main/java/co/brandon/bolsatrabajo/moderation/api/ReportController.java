package co.brandon.bolsatrabajo.moderation.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.moderation.application.ReportService;
import co.brandon.bolsatrabajo.moderation.dto.CreateReportRequest;
import co.brandon.bolsatrabajo.moderation.dto.ReportResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReportResponse> create(Authentication authentication,
            @Valid @RequestBody CreateReportRequest request) {
        return ApiResponse.created(reports.submit(authentication.getName(), request));
    }
}
