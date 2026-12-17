package com.financialassistant.transfer;

import com.financialassistant.common.BusinessException;
import com.financialassistant.transfer.TransferDtos.TransferRequest;
import com.financialassistant.transfer.TransferDtos.TransferResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {
    private final TransferService service;

    @GetMapping
    public List<TransferResponse> list(@RequestParam(required = false) Long userId,
                                       @RequestParam(required = false) Long accountId) {
        if (userId == null && accountId == null) throw new BusinessException("Specifica userId sau accountId");
        return service.list(userId, accountId);
    }

    @GetMapping("/{id}")
    public TransferResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse create(@Valid @RequestBody TransferRequest request) {
        return service.create(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
