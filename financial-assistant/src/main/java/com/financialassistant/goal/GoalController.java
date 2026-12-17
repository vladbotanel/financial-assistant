package com.financialassistant.goal;

import com.financialassistant.goal.GoalDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/goals")
@RequiredArgsConstructor
public class GoalController {
    private final GoalService service;

    @GetMapping
    public List<GoalResponse> list(@RequestParam Long userId, @RequestParam(required = false) GoalStatus status) {
        return service.list(userId, status);
    }

    @GetMapping("/{id}")
    public GoalResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GoalResponse create(@Valid @RequestBody GoalRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public GoalResponse update(@PathVariable Long id, @Valid @RequestBody GoalRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/{id}/contributions")
    public List<ContributionResponse> contributions(@PathVariable Long id) {
        return service.listContributions(id);
    }

    @PostMapping("/{id}/contributions")
    @ResponseStatus(HttpStatus.CREATED)
    public GoalResponse contribute(@PathVariable Long id, @Valid @RequestBody ContributionRequest request) {
        return service.contribute(id, request);
    }

    @DeleteMapping("/{id}/contributions/{contributionId}")
    public GoalResponse deleteContribution(@PathVariable Long id, @PathVariable Long contributionId) {
        return service.deleteContribution(id, contributionId);
    }
}
