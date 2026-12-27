package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.finance.application.dto.request.AwardScholarshipRequest;
import com.schoolmanagement.finance.application.dto.request.DiscountRequest;
import com.schoolmanagement.finance.application.dto.request.OptionalFeeRequest;
import com.schoolmanagement.finance.application.dto.response.StudentFeeProfileResponse;
import com.schoolmanagement.finance.application.port.BalanceReader;
import com.schoolmanagement.finance.domain.model.AppliesTo;
import com.schoolmanagement.finance.domain.model.FeeCategory;
import com.schoolmanagement.finance.domain.model.FeeDiscount;
import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.model.Scholarship;
import com.schoolmanagement.finance.domain.model.StudentFeeAccount;
import com.schoolmanagement.finance.domain.model.StudentOptionalFee;
import com.schoolmanagement.finance.domain.model.StudentScholarship;
import com.schoolmanagement.finance.domain.repository.FeeCategoryRepository;
import com.schoolmanagement.finance.domain.repository.FeeDiscountRepository;
import com.schoolmanagement.finance.domain.repository.PaymentRepository;
import com.schoolmanagement.finance.domain.repository.ScholarshipRepository;
import com.schoolmanagement.finance.domain.repository.StudentOptionalFeeRepository;
import com.schoolmanagement.finance.domain.repository.StudentScholarshipRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A student's fee account, optional services, discounts and scholarship awards. */
@Service
public class ManageStudentFeesUseCase {

    private final FeeAccounts accounts;
    private final FeeCategoryRepository categories;
    private final StudentOptionalFeeRepository optionalFees;
    private final FeeDiscountRepository discounts;
    private final ScholarshipRepository scholarships;
    private final StudentScholarshipRepository awards;
    private final PaymentRepository payments;
    private final BalanceReader balances;
    private final StudentsApi students;

    public ManageStudentFeesUseCase(FeeAccounts accounts, FeeCategoryRepository categories,
                                    StudentOptionalFeeRepository optionalFees, FeeDiscountRepository discounts,
                                    ScholarshipRepository scholarships, StudentScholarshipRepository awards,
                                    PaymentRepository payments, BalanceReader balances, StudentsApi students) {
        this.accounts = accounts;
        this.categories = categories;
        this.optionalFees = optionalFees;
        this.discounts = discounts;
        this.scholarships = scholarships;
        this.awards = awards;
        this.payments = payments;
        this.balances = balances;
        this.students = students;
    }

    /** The profile; creates the account (control number) on first use. */
    @Transactional
    public StudentFeeProfileResponse profile(UUID studentId) {
        requireStudent(studentId);
        StudentFeeAccount account = accounts.ensure(studentId);
        List<BalanceReader.InvoiceBalance> rows = balances.ofStudents(List.of(studentId));
        var billed = Money.sum(rows.stream().map(BalanceReader.InvoiceBalance::total).toList());
        var paid = Money.sum(rows.stream().map(BalanceReader.InvoiceBalance::paid).toList());
        var credit = Money.sum(payments.findConfirmedOfStudent(studentId).stream().map(Payment::unallocated).toList());
        return new StudentFeeProfileResponse(studentId, account.getControlNumber(), account.getCurrencyCode(), billed, paid,
                Money.subtract(billed, paid), credit,
                optionalFees.findByStudentId(studentId).stream().map(o -> new StudentFeeProfileResponse.OptionalFee(o.getId(),
                        o.getCategory().getId(), o.getCategory().getName(), o.getAcademicYearId())).toList(),
                discounts.findByStudentId(studentId).stream().map(d -> new StudentFeeProfileResponse.Discount(d.getId(),
                        d.getCategory() == null ? null : d.getCategory().getId(),
                        d.getCategory() == null ? null : d.getCategory().getName(), d.getAcademicYearId(), d.getType().name(),
                        d.getValue(), d.getReason())).toList(),
                awards.findByStudentIdOrderByEffectiveFromDesc(studentId).stream().map(a -> new StudentFeeProfileResponse.Award(
                        a.getId(), a.getScholarship().getId(), a.getScholarship().getName(), a.getScholarship().getType().name(),
                        a.getScholarship().getValue(), a.getEffectiveFrom(), a.getEffectiveTo())).toList());
    }

    @Transactional
    public StudentFeeProfileResponse subscribe(UUID studentId, OptionalFeeRequest request) {
        requireStudent(studentId);
        FeeCategory category = requireCategory(request.categoryId());
        if (category.getAppliesTo() != AppliesTo.OPTIONAL) {
            throw new BusinessRuleViolationException("NOT_OPTIONAL", category.getName() + " is not an optional fee.");
        }
        if (!optionalFees.existsByStudentIdAndCategoryIdAndAcademicYearId(studentId, category.getId(), request.academicYearId())) {
            optionalFees.save(new StudentOptionalFee(studentId, category, request.academicYearId()));
        }
        return profile(studentId);
    }

    @Transactional
    public StudentFeeProfileResponse unsubscribe(UUID studentId, UUID optionalFeeId) {
        StudentOptionalFee fee = optionalFees.findById(optionalFeeId)
                .filter(f -> f.getStudentId().equals(studentId))
                .orElseThrow(() -> new ResourceNotFoundException("Optional fee", optionalFeeId));
        optionalFees.delete(fee);
        return profile(studentId);
    }

    @Transactional
    public StudentFeeProfileResponse addDiscount(UUID studentId, DiscountRequest request) {
        requireStudent(studentId);
        FeeCategory category = request.categoryId() == null ? null : requireCategory(request.categoryId());
        discounts.save(new FeeDiscount(studentId, category, request.academicYearId(), request.type(), request.value(),
                request.reason(), CurrentUser.findUserId().orElse(null)));
        return profile(studentId);
    }

    @Transactional
    public StudentFeeProfileResponse removeDiscount(UUID studentId, UUID discountId) {
        FeeDiscount discount = discounts.findById(discountId).filter(d -> d.getStudentId().equals(studentId))
                .orElseThrow(() -> new ResourceNotFoundException("Discount", discountId));
        discounts.delete(discount);
        return profile(studentId);
    }

    @Transactional
    public StudentFeeProfileResponse award(UUID studentId, AwardScholarshipRequest request) {
        requireStudent(studentId);
        Scholarship scholarship = scholarships.findById(request.scholarshipId())
                .orElseThrow(() -> new ResourceNotFoundException("Scholarship", request.scholarshipId()));
        awards.save(new StudentScholarship(studentId, scholarship, request.effectiveFrom(), request.effectiveTo()));
        return profile(studentId);
    }

    @Transactional
    public StudentFeeProfileResponse endAward(UUID studentId, UUID awardId, LocalDate endDate) {
        StudentScholarship award = awards.findById(awardId).filter(a -> a.getStudentId().equals(studentId))
                .orElseThrow(() -> new ResourceNotFoundException("Scholarship award", awardId));
        award.end(endDate);
        return profile(studentId);
    }

    private void requireStudent(UUID studentId) {
        students.findStudent(studentId).orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
    }

    private FeeCategory requireCategory(UUID id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fee category", id));
    }
}
