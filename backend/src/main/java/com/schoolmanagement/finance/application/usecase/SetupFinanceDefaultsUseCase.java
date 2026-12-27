package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.finance.domain.model.AppliesTo;
import com.schoolmanagement.finance.domain.model.FeeCategory;
import com.schoolmanagement.finance.domain.repository.FeeCategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Default fee categories of a new school (idempotent: existing codes are left alone). */
@Service
public class SetupFinanceDefaultsUseCase {

    record DefaultCategory(String code, String name, AppliesTo appliesTo) {
    }

    static final List<DefaultCategory> DEFAULTS = List.of(
            new DefaultCategory("TUITION", "Tuition", AppliesTo.ALL),
            new DefaultCategory("EXAMINATION", "Examination fee", AppliesTo.ALL),
            new DefaultCategory("BOARDING", "Boarding", AppliesTo.BOARDERS),
            new DefaultCategory("TRANSPORT", "Transport", AppliesTo.OPTIONAL),
            new DefaultCategory("MEALS", "Meals", AppliesTo.OPTIONAL),
            new DefaultCategory("UNIFORM", "Uniform", AppliesTo.OPTIONAL));

    private final FeeCategoryRepository categories;

    public SetupFinanceDefaultsUseCase(FeeCategoryRepository categories) {
        this.categories = categories;
    }

    /** @return number of categories created */
    @Transactional
    public int apply() {
        int created = 0;
        for (DefaultCategory d : DEFAULTS) {
            if (!categories.existsByCode(d.code())) {
                categories.save(new FeeCategory(d.name(), d.code(), d.appliesTo()));
                created++;
            }
        }
        return created;
    }
}
