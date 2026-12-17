package com.financialassistant.recurring;

import com.financialassistant.recurring.RecurringDtos.ProcessResult;
import com.financialassistant.recurring.RecurringDtos.RecurringPaymentRequest;
import com.financialassistant.recurring.RecurringDtos.RecurringPaymentResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/recurring-payments")
@RequiredArgsConstructor
public class RecurringPaymentController {
    private final RecurringPaymentService service;

    @GetMapping
    public List<RecurringPaymentResponse> list(@RequestParam Long userId) {
        return service.list(userId);
    }

    /** Platile care urmeaza in urmatoarele `days` zile. */
    @GetMapping("/upcoming")
    public List<RecurringPaymentResponse> upcoming(@RequestParam Long userId, @RequestParam(defaultValue = "30") int days) {
        return service.upcoming(userId, days);
    }

    @GetMapping("/{id}")
    public RecurringPaymentResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringPaymentResponse create(@Valid @RequestBody RecurringPaymentRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public RecurringPaymentResponse update(@PathVariable Long id, @Valid @RequestBody RecurringPaymentRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    /**
     * Ruleaza manual jobul zilnic (remindere + plati scadente). Cu `date` se poate simula o zi din viitor,
     * util la prezentare: POST /api/recurring-payments/process?date=2027-01-05
     */
    @PostMapping("/process")
    public ProcessResult process(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.runDaily(date == null ? LocalDate.now() : date);
    }
}
