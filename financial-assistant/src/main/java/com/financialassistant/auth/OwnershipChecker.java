package com.financialassistant.auth;

import com.financialassistant.common.BusinessException;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Verifica faptul ca un utilizator obisnuit lucreaza doar cu datele lui.
 * Pentru fiecare tip de resursa stim cum ajungem de la id la proprietar (ex: tranzactie -> cont -> utilizator).
 */
@Component
@RequiredArgsConstructor
public class OwnershipChecker {
    /** resursa din URL (/api/{resursa}/{id}) -> query care intoarce id-ul proprietarului */
    private static final Map<String, String> OWNER_QUERIES = Map.of(
            "accounts", "select e.user.id from Account e where e.id = :id",
            "categories", "select e.user.id from Category e where e.id = :id",
            "budgets", "select e.user.id from Budget e where e.id = :id",
            "goals", "select e.user.id from SavingsGoal e where e.id = :id",
            "notifications", "select e.user.id from Notification e where e.id = :id",
            "recurring-payments", "select e.user.id from RecurringPayment e where e.id = :id",
            "transactions", "select e.account.user.id from Transaction e where e.id = :id",
            "transfers", "select e.fromAccount.user.id from Transfer e where e.id = :id");

    /** campuri / parametri care trimit la date ale unui utilizator -> resursa careia ii apartin */
    private static final Map<String, String> REFERENCE_FIELDS = Map.of(
            "accountId", "accounts",
            "fromAccountId", "accounts",
            "toAccountId", "accounts",
            "categoryId", "categories",
            "goalId", "goals");

    private final EntityManager em;

    public static boolean isOwned(String resource) {
        return OWNER_QUERIES.containsKey(resource);
    }

    /** Verifica un camp de tip "userId" / "accountId" / ... primit in URL sau in corpul cererii. */
    @Transactional(readOnly = true)
    public void checkField(CurrentUser user, String field, Object value) {
        if (user.isAdmin() || !(value instanceof Number number)) return;
        long id = number.longValue();
        if ("userId".equals(field)) {
            if (id != user.id()) throw forbidden();
            return;
        }
        String resource = REFERENCE_FIELDS.get(field);
        if (resource != null) checkResource(user, resource, id);
    }

    /** Daca resursa exista si nu e a utilizatorului -> 403. Daca nu exista, lasam serviciul sa raspunda 404. */
    @Transactional(readOnly = true)
    public void checkResource(CurrentUser user, String resource, long id) {
        if (user.isAdmin()) return;
        String query = OWNER_QUERIES.get(resource);
        if (query == null) return;
        List<Long> owners = em.createQuery(query, Long.class).setParameter("id", id).getResultList();
        if (!owners.isEmpty() && !owners.get(0).equals(user.id())) throw forbidden();
    }

    public static boolean isReferenceField(String name) {
        return "userId".equals(name) || REFERENCE_FIELDS.containsKey(name);
    }

    static BusinessException forbidden() {
        return new BusinessException(HttpStatus.FORBIDDEN, "Nu ai acces la datele altui utilizator");
    }
}
