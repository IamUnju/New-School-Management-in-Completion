package com.schoolmanagement.finance.application.dto.response;

import com.schoolmanagement.finance.domain.model.FeeStructure;
import com.schoolmanagement.finance.domain.model.FeeStructureItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** @param termTotals total per term id ("ANNUAL" for once-a-year charges) */
public record FeeStructureResponse(UUID id, UUID academicYearId, UUID gradeLevelId, String gradeLevelName, String name,
                                   LocalDate effectiveFrom, LocalDate effectiveTo, String status, BigDecimal total,
                                   List<Item> items) {

    public record Item(UUID id, UUID categoryId, String categoryName, String categoryCode, String appliesTo, UUID termId,
                       String termName, BigDecimal amount, LocalDate dueDate) {
    }

    public static FeeStructureResponse from(FeeStructure s, String gradeLevelName, Map<UUID, String> termNames) {
        List<Item> items = s.getItems().stream()
                .sorted(Comparator.comparing((FeeStructureItem i) -> i.getTermId() == null ? "" : termNames.getOrDefault(i.getTermId(), ""))
                        .thenComparing(i -> i.getCategory().getName()))
                .map(i -> new Item(i.getId(), i.getCategory().getId(), i.getCategory().getName(), i.getCategory().getCode(),
                        i.getCategory().getAppliesTo().name(), i.getTermId(),
                        i.getTermId() == null ? null : termNames.get(i.getTermId()), i.getAmount(), i.getDueDate()))
                .toList();
        return new FeeStructureResponse(s.getId(), s.getAcademicYearId(), s.getGradeLevelId(), gradeLevelName, s.getName(),
                s.getEffectiveFrom(), s.getEffectiveTo(), s.getStatus().name(), s.total(), items);
    }
}
