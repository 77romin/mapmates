package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.report.ReportRequest;
import com.ssafy.mapmates.dto.report.ReportResponse;
import com.ssafy.mapmates.service.ReportService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reportService;

    /** G1 */
    @PostMapping
    public ReportResponse report(@LoginMember LoginUser user, @Valid @RequestBody ReportRequest req) {
        return reportService.report(user.id(), req);
    }
}
