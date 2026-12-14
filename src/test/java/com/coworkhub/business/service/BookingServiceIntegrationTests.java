package com.coworkhub.business.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.coworkhub.business.exception.RuleViolationException;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.presentation.dto.ApiDtos.BookingCreateRequest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
class BookingServiceIntegrationTests {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private MemberService memberService;

    @Autowired
    private MembershipPlanRepository planRepository;

    @Autowired
    private Clock clock;

    @Test
    @Transactional
    void adjacentBookingsDoNotOverlapAndConflictsUseRn01() {
        LocalDate day = LocalDate.now(clock).plusDays(2);
        BookingCreateRequest adjacentToSeededBooking = request(
                1L, 1L, day.atTime(10, 0), day.atTime(11, 0));

        var created = bookingService.create(adjacentToSeededBooking);

        assertThat(created.status()).isEqualTo(BookingStatus.PENDING);
        assertThatThrownBy(() -> bookingService.create(adjacentToSeededBooking))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        exception -> assertThat(exception.getCodigo()).isEqualTo("RN-01"));
    }

    @Test
    @Transactional
    void partialCancellationStillConsumesIncludedHours() {
        MembershipPlan plan = planRepository.findById(3L).orElseThrow();
        plan.setIncludedHoursPerMonth(0);
        planRepository.save(plan);
        LocalDateTime start = LocalDate.now(clock).plusDays(1).atTime(10, 0);
        var before = memberService.consumption(3L, null);
        var created = bookingService.create(request(3L, 1L, start, start.plusHours(1)));

        var cancellation = bookingService.cancel(created.id());
        var after = memberService.consumption(3L, null);

        assertThat(cancellation.cancellationFee()).isPositive();
        assertThat(after.usedHours().subtract(before.usedHours()))
                .isEqualByComparingTo("1.00");
    }

    @Test
    @Transactional
    void durationMustBeInThirtyMinuteIncrements() {
        LocalDate day = LocalDate.now(clock).plusDays(10);
        BookingCreateRequest invalid = request(1L, 1L, day.atTime(10, 0), day.atTime(10, 45));

        assertThatThrownBy(() -> bookingService.create(invalid))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        exception -> assertThat(exception.getCodigo()).isEqualTo("RN-02"));
    }

    private BookingCreateRequest request(Long memberId, Long roomId, LocalDateTime start, LocalDateTime end) {
        return new BookingCreateRequest(memberId, roomId, start, end, 1, null);
    }
}
