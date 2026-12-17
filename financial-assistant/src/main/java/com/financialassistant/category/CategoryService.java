package com.financialassistant.category;

import com.financialassistant.budget.BudgetRepository;
import com.financialassistant.category.CategoryDtos.CategoryRequest;
import com.financialassistant.category.CategoryDtos.CategoryResponse;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.recurring.RecurringPaymentRepository;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transaction.TransactionType;
import com.financialassistant.user.User;
import com.financialassistant.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {
    private final CategoryRepository categories;
    private final UserRepository users;
    private final TransactionRepository transactions;
    private final RecurringPaymentRepository recurringPayments;
    private final BudgetRepository budgets;

    /** Categoriile create automat pentru fiecare utilizator nou. */
    static final List<Object[]> DEFAULTS = List.of(
            new Object[]{"Mancare", TransactionType.EXPENSE, "#4CAF50"},
            new Object[]{"Restaurante", TransactionType.EXPENSE, "#FF9800"},
            new Object[]{"Transport", TransactionType.EXPENSE, "#2196F3"},
            new Object[]{"Locuinta", TransactionType.EXPENSE, "#795548"},
            new Object[]{"Facturi", TransactionType.EXPENSE, "#607D8B"},
            new Object[]{"Divertisment", TransactionType.EXPENSE, "#9C27B0"},
            new Object[]{"Sanatate", TransactionType.EXPENSE, "#F44336"},
            new Object[]{"Shopping", TransactionType.EXPENSE, "#E91E63"},
            new Object[]{"Educatie", TransactionType.EXPENSE, "#3F51B5"},
            new Object[]{"Altele", TransactionType.EXPENSE, "#9E9E9E"},
            new Object[]{"Salariu", TransactionType.INCOME, "#2E7D32"},
            new Object[]{"Bursa", TransactionType.INCOME, "#00897B"},
            new Object[]{"Cadouri", TransactionType.INCOME, "#FFC107"},
            new Object[]{"Alte venituri", TransactionType.INCOME, "#8BC34A"}
    );

    public Category getEntity(Long id) {
        return categories.findById(id).orElseThrow(() -> new NotFoundException("Categoria", id));
    }

    @Transactional
    public void createDefaults(User user) {
        for (Object[] d : DEFAULTS) {
            categories.save(new Category((String) d[0], (TransactionType) d[1], (String) d[2], user));
        }
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(Long userId, TransactionType type) {
        requireUser(userId);
        List<Category> result = type == null
                ? categories.findByUserIdOrderByName(userId)
                : categories.findByUserIdAndTypeOrderByName(userId, type);
        return result.stream().map(CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(Long id) {
        return CategoryResponse.from(getEntity(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        User user = requireUser(request.userId());
        if (categories.existsByUserIdAndTypeAndNameIgnoreCase(user.getId(), request.type(), request.name().trim())) {
            throw BusinessException.conflict("Categoria '" + request.name() + "' exista deja");
        }
        Category category = new Category(request.name().trim(), request.type(), request.color(), user);
        return CategoryResponse.from(categories.save(category));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getEntity(id);
        // o plata recurenta sau un buget pe o categorie devenita de VENIT ar produce date inconsistente
        if (request.type() != category.getType() && (transactions.existsByCategoryId(id)
                || recurringPayments.existsByCategoryId(id) || budgets.existsByCategoryId(id))) {
            throw BusinessException.conflict("Nu poti schimba tipul unei categorii folosite de tranzactii, "
                    + "plati recurente sau bugete");
        }
        if (!category.getName().equalsIgnoreCase(request.name().trim())
                && categories.existsByUserIdAndTypeAndNameIgnoreCase(category.getUser().getId(), request.type(), request.name().trim())) {
            throw BusinessException.conflict("Categoria '" + request.name() + "' exista deja");
        }
        category.setName(request.name().trim());
        category.setType(request.type());
        category.setColor(request.color());
        return CategoryResponse.from(category);
    }

    /** O categorie folosita de tranzactii sau plati recurente nu se poate sterge; bugetele ei se sterg odata cu ea. */
    @Transactional
    public void delete(Long id) {
        Category category = getEntity(id);
        if (transactions.existsByCategoryId(id) || recurringPayments.existsByCategoryId(id)) {
            throw BusinessException.conflict("Categoria '" + category.getName()
                    + "' este folosita de tranzactii sau plati recurente si nu poate fi stearsa");
        }
        budgets.deleteByCategoryId(id);
        categories.delete(category);
    }

    @Transactional
    public void deleteAllForUser(Long userId) {
        categories.deleteByUserId(userId);
    }

    private User requireUser(Long userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Utilizatorul", userId));
    }
}
