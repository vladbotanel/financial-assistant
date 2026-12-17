package com.financialassistant.transfer;

import com.financialassistant.account.Account;
import com.financialassistant.account.AccountService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.Money;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.notification.LiveUpdatePublisher;
import com.financialassistant.transfer.TransferDtos.TransferRequest;
import com.financialassistant.transfer.TransferDtos.TransferResponse;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TransferService {
    private final TransferRepository transfers;
    private final AccountService accountService;
    private final UserService userService;
    private final LiveUpdatePublisher live;

    @Transactional(readOnly = true)
    public List<TransferResponse> list(Long userId, Long accountId) {
        List<Transfer> result;
        if (accountId != null) {
            result = transfers.findByAccountId(accountId);
        } else {
            userService.getEntity(userId);
            result = transfers.findByUserId(userId);
        }
        return result.stream().map(TransferResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TransferResponse get(Long id) {
        return TransferResponse.from(getEntity(id));
    }

    /**
     * Operatie atomica: banii ies dintr-un cont si intra in celalalt in aceeasi tranzactie de baza de date.
     * Daca orice pas esueaza (ex: fonduri insuficiente), nu se modifica nimic.
     */
    @Transactional
    public TransferResponse create(TransferRequest request) {
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new BusinessException("Contul sursa si contul destinatie trebuie sa fie diferite");
        }
        Account from = accountService.getEntity(request.fromAccountId());
        Account to = accountService.getEntity(request.toAccountId());
        if (!from.getUser().getId().equals(to.getUser().getId())) {
            throw new BusinessException("Transferurile se pot face doar intre conturile aceluiasi utilizator");
        }
        if (!from.getCurrency().equals(to.getCurrency())) {
            throw new BusinessException("Conturile au monede diferite (" + from.getCurrency() + " / " + to.getCurrency() + ")");
        }
        BigDecimal amount = Money.of(request.amount());
        accountService.applyDelta(from, amount.negate());
        accountService.applyDelta(to, amount);

        Transfer t = new Transfer();
        t.setFromAccount(from);
        t.setToAccount(to);
        t.setAmount(amount);
        t.setDescription(request.description());
        t.setDate(request.date() == null ? LocalDate.now() : request.date());
        TransferResponse dto = TransferResponse.from(transfers.save(t));
        live.sendUpdate(from.getUser().getId(), "TRANSFER_CREATED", dto);
        return dto;
    }

    /** Anularea unui transfer muta banii inapoi. */
    @Transactional
    public void delete(Long id) {
        Transfer t = getEntity(id);
        if (t.getFromAccount().isDeleted() || t.getToAccount().isDeleted()) {
            throw new BusinessException("Transferul implica un cont sters si nu mai poate fi anulat");
        }
        accountService.applyDelta(t.getToAccount(), t.getAmount().negate());
        accountService.applyDelta(t.getFromAccount(), t.getAmount());
        transfers.delete(t);
        live.sendUpdate(t.getFromAccount().getUser().getId(), "TRANSFER_DELETED", id);
    }

    private Transfer getEntity(Long id) {
        return transfers.findById(id).orElseThrow(() -> new NotFoundException("Transferul", id));
    }
}
