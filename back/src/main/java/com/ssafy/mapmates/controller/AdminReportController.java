package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.dto.report.AdminReportResponse;
import com.ssafy.mapmates.dto.report.HandleReportRequest;
import com.ssafy.mapmates.dto.report.HandleReportResponse;
import com.ssafy.mapmates.service.ReportService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {
    private final ReportService reportService;

    /** H1 */
    @GetMapping
    public PageResponse<AdminReportResponse> reports(@LoginMember(admin = true) LoginUser admin,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return reportService.getReports(status, page, size);
    }

    /** H2 */
    @PatchMapping("/{reportId}")
    public HandleReportResponse handle(@LoginMember(admin = true) LoginUser admin, @PathVariable int reportId,
            @Valid @RequestBody HandleReportRequest req) {
        return reportService.handle(admin.id(), reportId, req);
    }
}
