package com.financialassistant.recurring;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Job care ruleaza zilnic (si o data la pornire, ca sa recupereze ce s-a pierdut cat serverul a fost oprit). */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecurringPaymentScheduler {
    private final RecurringPaymentService service;

    @Scheduled(cron = "${app.recurring.cron}")
    public void daily() {
        run();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }

    private void run() {
        try {
            service.runDaily(LocalDate.now());
        } catch (Exception e) {
            log.error("Eroare la procesarea platilor recurente", e);
        }
    }
}
