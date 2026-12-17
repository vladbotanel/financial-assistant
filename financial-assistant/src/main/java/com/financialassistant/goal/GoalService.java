package com.financialassistant.goal;

import com.financialassistant.account.Account;
import com.financialassistant.account.AccountService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.Money;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.goal.GoalDtos.*;
import com.financialassistant.notification.LiveUpdatePublisher;
import com.financialassistant.notification.NotificationService;
import com.financialassistant.notification.NotificationType;
import com.financialassistant.user.User;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GoalService {
    private final SavingsGoalRepository goals;
    private final GoalContributionRepository contributions;
    private final AccountService accountService;
    private final UserService userService;
    private final NotificationService notifications;
    private final LiveUpdatePublisher live;

    @Transactional(readOnly = true)
    public List<GoalResponse> list(Long userId, GoalStatus status) {
        userService.getEntity(userId);
        List<SavingsGoal> result = status == null
                ? goals.findByUserIdOrderByDeadlineAsc(userId)
                : goals.findByUserIdAndStatusOrderByDeadlineAsc(userId, status);
        return result.stream().map(GoalResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public GoalResponse get(Long id) {
        return GoalResponse.from(getEntity(id));
    }

    @Transactional
    public GoalResponse create(GoalRequest request) {
        User user = userService.getEntity(request.userId());
        SavingsGoal g = new SavingsGoal();
        g.setUser(user);
        g.setName(request.name().trim());
        g.setTargetAmount(Money.of(request.targetAmount()));
        g.setDeadline(request.deadline());
        return GoalResponse.from(goals.save(g));
    }

    @Transactional
    public GoalResponse update(Long id, GoalRequest request) {
        SavingsGoal g = getEntity(id);
        g.setName(request.name().trim());
        g.setTargetAmount(Money.of(request.targetAmount()));
        g.setDeadline(request.deadline());
        g.setStatus(g.getCurrentAmount().compareTo(g.getTargetAmount()) >= 0 ? GoalStatus.COMPLETED : GoalStatus.ACTIVE);
        return GoalResponse.from(g);
    }

    /** La stergerea unui obiectiv, banii pusi deoparte se intorc in conturile din care au venit. */
    @Transactional
    public void delete(Long id) {
        SavingsGoal g = getEntity(id);
        for (GoalContribution c : contributions.findByGoalIdOrderByDateDescIdDesc(id)) {
            accountService.applyDelta(c.getAccount(), c.getAmount());
        }
        contributions.deleteByGoalId(id);
        goals.delete(g);
        live.sendUpdate(g.getUser().getId(), "GOAL_DELETED", id);
    }

    @Transactional(readOnly = true)
    public List<ContributionResponse> listContributions(Long goalId) {
        getEntity(goalId);
        return contributions.findByGoalIdOrderByDateDescIdDesc(goalId).stream().map(ContributionResponse::from).toList();
    }

    /**
     * Operatie complexa: muta bani dintr-un cont in obiectiv. Scade soldul contului, creste suma stransa,
     * iar cand tinta e atinsa marcheaza obiectivul COMPLETED si trimite notificare live.
     */
    @Transactional
    public GoalResponse contribute(Long goalId, ContributionRequest request) {
        SavingsGoal g = getEntity(goalId);
        if (g.getStatus() == GoalStatus.COMPLETED) {
            throw new BusinessException("Obiectivul '" + g.getName() + "' este deja atins");
        }
        Account account = accountService.getEntity(request.accountId());
        if (!account.getUser().getId().equals(g.getUser().getId())) {
            throw new BusinessException("Contul nu apartine acestui utilizator");
        }
        BigDecimal amount = Money.of(request.amount());
        accountService.applyDelta(account, amount.negate());

        GoalContribution c = new GoalContribution();
        c.setGoal(g);
        c.setAccount(account);
        c.setAmount(amount);
        c.setDate(request.date() == null ? LocalDate.now() : request.date());
        c.setNote(request.note());
        contributions.save(c);

        g.setCurrentAmount(Money.of(g.getCurrentAmount().add(amount)));
        if (g.getCurrentAmount().compareTo(g.getTargetAmount()) >= 0) {
            g.setStatus(GoalStatus.COMPLETED);
            notifications.notify(g.getUser(), NotificationType.GOAL_REACHED, "Obiectiv atins: " + g.getName(),
                    "Felicitari! Ai strans " + g.getCurrentAmount() + " " + g.getUser().getCurrency()
                            + " pentru '" + g.getName() + "'.");
        }
        GoalResponse dto = GoalResponse.from(g);
        live.sendUpdate(g.getUser().getId(), "GOAL_UPDATED", dto);
        return dto;
    }

    /** Anuleaza o contributie: banii se intorc in cont. */
    @Transactional
    public GoalResponse deleteContribution(Long goalId, Long contributionId) {
        SavingsGoal g = getEntity(goalId);
        GoalContribution c = contributions.findById(contributionId)
                .filter(x -> x.getGoal().getId().equals(goalId))
                .orElseThrow(() -> new NotFoundException("Contributia", contributionId));
        accountService.applyDelta(c.getAccount(), c.getAmount());
        g.setCurrentAmount(Money.of(g.getCurrentAmount().subtract(c.getAmount())));
        if (g.getCurrentAmount().compareTo(g.getTargetAmount()) < 0) g.setStatus(GoalStatus.ACTIVE);
        contributions.delete(c);
        GoalResponse dto = GoalResponse.from(g);
        live.sendUpdate(g.getUser().getId(), "GOAL_UPDATED", dto);
        return dto;
    }

    private SavingsGoal getEntity(Long id) {
        return goals.findById(id).orElseThrow(() -> new NotFoundException("Obiectivul", id));
    }
}
