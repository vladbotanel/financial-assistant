package com.financialassistant.budget;

import com.financialassistant.budget.BudgetDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
public class BudgetController {
    private final BudgetService service;

    @GetMapping
    public List<BudgetResponse> list(@RequestParam Long userId,
                                     @RequestParam(required = false) Integer year,
                                     @RequestParam(required = false) Integer month) {
        return service.list(userId, year, month);
    }

    /** Ex: GET /api/budgets/status?userId=1 (luna curenta) sau cu year & month. */
    @GetMapping("/status")
    public List<BudgetStatus> status(@RequestParam Long userId,
                                     @RequestParam(required = false) Integer year,
                                     @RequestParam(required = false) Integer month) {
        YearMonth now = YearMonth.now();
        return service.status(userId, year == null ? now.getYear() : year, month == null ? now.getMonthValue() : month);
    }

    @GetMapping("/{id}")
    public BudgetResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BudgetResponse create(@Valid @RequestBody BudgetRequest request) {
        return service.create(request);
    }

    @PostMapping("/copy")
    @ResponseStatus(HttpStatus.CREATED)
    public List<BudgetResponse> copy(@Valid @RequestBody CopyBudgetsRequest request) {
        return service.copy(request);
    }

    @PutMapping("/{id}")
    public BudgetResponse update(@PathVariable Long id, @Valid @RequestBody BudgetRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
