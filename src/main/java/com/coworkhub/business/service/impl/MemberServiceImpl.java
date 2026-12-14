package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.DuplicateResourceException;
import com.coworkhub.business.exception.ForbiddenOperationException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.exception.RuleViolationException;
import com.coworkhub.business.service.MemberService;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.persistence.entity.enums.MemberStatus;
import com.coworkhub.persistence.entity.enums.Role;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.presentation.dto.ApiDtos.ConsumptionResponse;
import com.coworkhub.presentation.dto.ApiDtos.MemberCreateRequest;
import com.coworkhub.presentation.dto.ApiDtos.MemberResponse;
import com.coworkhub.presentation.dto.ApiDtos.MemberUpdateRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MemberServiceImpl implements MemberService {

    private static final Set<BookingStatus> USAGE_STATUSES =
            Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED);

    private final MemberRepository memberRepository;
    private final MembershipPlanRepository planRepository;
    private final UserAccountRepository userAccountRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public MemberServiceImpl(
            MemberRepository memberRepository,
            MembershipPlanRepository planRepository,
            UserAccountRepository userAccountRepository,
            BookingRepository bookingRepository,
            PasswordEncoder passwordEncoder,
            Clock clock) {
        this.memberRepository = memberRepository;
        this.planRepository = planRepository;
        this.userAccountRepository = userAccountRepository;
        this.bookingRepository = bookingRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    public List<MemberResponse> findMembers(String name, MemberStatus status) {
        return memberRepository.findByFilters(name, status).stream().map(this::toResponse).toList();
    }

    @Override
    public MemberResponse findMember(Long id) {
        Member member = findById(id);
        assertOwnerWhenMember(member);
        return toResponse(member);
    }

    @Override
    @Transactional
    public MemberResponse createMember(MemberCreateRequest request) {
        if (memberRepository.existsByDocumentNumberIgnoreCase(request.documentNumber().trim())) {
            throw new DuplicateResourceException("Ya existe un miembro con ese documento");
        }
        if (memberRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new DuplicateResourceException("Ya existe un miembro con ese email");
        }
        if (userAccountRepository.existsByUsernameIgnoreCase(request.username().trim())) {
            throw new DuplicateResourceException("Ya existe una cuenta con ese usuario");
        }
        MembershipPlan plan = findPlan(request.planId());
        Member member = new Member(
                request.documentNumber().trim(),
                request.fullName().trim(),
                request.email().trim(),
                MemberStatus.ACTIVE,
                plan);
        member = memberRepository.save(member);
        UserAccount account = new UserAccount(
                request.username().trim(),
                passwordEncoder.encode(request.password()),
                Role.MEMBER,
                member);
        userAccountRepository.save(account);
        member.setUserAccount(account);
        return toResponse(member);
    }

    @Override
    @Transactional
    public MemberResponse updateMember(Long id, MemberUpdateRequest request) {
        Member member = findById(id);
        if (memberRepository.existsByEmailIgnoreCaseAndIdNot(request.email().trim(), id)) {
            throw new DuplicateResourceException("Ya existe un miembro con ese email");
        }
        member.setFullName(request.fullName().trim());
        member.setEmail(request.email().trim());
        member.setPlan(findPlan(request.planId()));
        return toResponse(memberRepository.save(member));
    }

    @Override
    @Transactional
    public MemberResponse changeStatus(Long id, MemberStatus status) {
        Member member = findById(id);
        member.setStatus(status);
        return toResponse(memberRepository.save(member));
    }

    @Override
    @Transactional
    public void deleteMember(Long id) {
        Member member = findById(id);
        if (bookingRepository.existsByMemberId(id)) {
            throw new RuleViolationException("RN-12", "No se puede eliminar un miembro que tiene reservas");
        }
        userAccountRepository.deleteByMemberId(id);
        memberRepository.delete(member);
    }

    @Override
    public ConsumptionResponse consumption(Long id, YearMonth month) {
        Member member = findById(id);
        assertOwnerWhenMember(member);
        YearMonth requestedMonth = month == null ? YearMonth.now(clock) : month;
        LocalDateTime from = requestedMonth.atDay(1).atStartOfDay();
        LocalDateTime until = requestedMonth.plusMonths(1).atDay(1).atStartOfDay();
        List<Booking> bookings = bookingRepository.findMonthlyUsageBookings(
                id, from, until, USAGE_STATUSES, BookingStatus.CANCELLED);
        BigDecimal used = bookings.stream()
                .map(this::durationHours)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal included = BigDecimal.valueOf(member.getPlan().getIncludedHoursPerMonth());
        BigDecimal remaining = included.subtract(used).max(BigDecimal.ZERO);
        BigDecimal overage = used.subtract(included).max(BigDecimal.ZERO);
        return new ConsumptionResponse(
                requestedMonth, included, used, remaining, overage.setScale(2, RoundingMode.HALF_UP));
    }

    private Member findById(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Miembro no encontrado"));
    }

    private MembershipPlan findPlan(Long id) {
        return planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Plan no encontrado"));
    }

    private void assertOwnerWhenMember(Member member) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_MEMBER"))) {
            return;
        }
        UserAccount account = userAccountRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ForbiddenOperationException("La cuenta no está vinculada a un miembro"));
        if (account.getMember() == null || !account.getMember().getId().equals(member.getId())) {
            throw new ForbiddenOperationException("Solo puedes consultar tus propios datos");
        }
    }

    private BigDecimal durationHours(Booking booking) {
        long minutes = Duration.between(booking.getStartTime(), booking.getEndTime()).toMinutes();
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private MemberResponse toResponse(Member member) {
        return new MemberResponse(
                member.getId(), member.getDocumentNumber(), member.getFullName(), member.getEmail(),
                member.getStatus(), member.getPlan().getId(), member.getPlan().getName(),
                member.getUserAccount() == null ? null : member.getUserAccount().getUsername());
    }
}
