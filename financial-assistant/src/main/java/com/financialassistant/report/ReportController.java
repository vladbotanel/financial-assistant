package com.financialassistant.report;

import com.financialassistant.report.ReportDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService service;

    @GetMapping("/dashboard")
    public Dashboard dashboard(@RequestParam Long userId) {
        return service.dashboard(userId);
    }

    /** Ex: GET /api/reports/monthly?userId=1&year=2026&month=12 (implicit luna curenta). */
    @GetMapping("/monthly")
    public MonthlyReport monthly(@RequestParam Long userId,
                                 @RequestParam(required = false) Integer year,
                                 @RequestParam(required = false) Integer month) {
        YearMonth now = YearMonth.now();
        return service.monthly(userId, year == null ? now.getYear() : year, month == null ? now.getMonthValue() : month);
    }

    @GetMapping("/trend")
    public List<MonthlyPoint> trend(@RequestParam Long userId, @RequestParam(defaultValue = "6") int months) {
        return service.trend(userId, months);
    }

    @GetMapping("/balance-history")
    public List<BalancePoint> balanceHistory(
            @RequestParam Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.balanceHistory(userId, from, to);
    }
}
