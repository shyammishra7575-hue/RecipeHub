package com.recipehub.report;

import com.recipehub.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Report a recipe, comment or review for moderation")
    public ResponseEntity<ReportService.ReportView> create(@Valid @RequestBody ReportService.ReportRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(CurrentUser.require(), req));
    }
}
