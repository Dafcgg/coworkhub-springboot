package com.coworkhub.business.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.coworkhub.business.exception.RuleViolationException;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.presentation.dto.ApiDtos.BookingCreateRequest;
import com.coworkhub.presentation.dto.ApiDtos.ServiceSelection;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class BookingRulesBoundaryTests {

    private static final ZoneId ZONE = ZoneId.of("America/Bogota");
    private static final LocalDateTime NOW = LocalDateTime.of(2040, 1, 15, 10, 0);

    @Autowired
    private BookingService bookingService;

    @Autowired
    private MembershipPlanRepository planRepository;

    @Autowired
    private AdditionalServiceRepository additionalServiceRepository;

    @MockitoBean(name = "appClock")
    private Clock clock;

    @BeforeEach
    void setFixedClock() {
        setNow(NOW);
    }

    @ParameterizedTest
    @ValueSource(ints = {29, 31, 481})
    void durationOutsideThirtyMinuteIncrementOrRangeReturnsRn02(int durationMinutes) {
        LocalDateTime start = NOW.plusDays(2).withHour(12);

        assertRule("RN-02", () -> bookingService.create(
                request(3L, 1L, start, start.plusMinutes(durationMinutes), 1, null)));
    }

    @ParameterizedTest
    @ValueSource(ints = {30, 480})
    void minimumAndMaximumDurationsAreAccepted(int durationMinutes) {
        LocalDateTime start = NOW.plusDays(2).withHour(12);

        assertThat(bookingService.create(
                request(3L, 1L, start, start.plusMinutes(durationMinutes), 1, null)).id())
                .isPositive();
    }

    @Test
    void reservationCannotCrossMidnight() {
        LocalDateTime start = NOW.plusDays(2).withHour(23).withMinute(0);

        assertRule("RN-02", () -> bookingService.create(
                request(3L, 1L, start, start.plusHours(1), 1, null)));
    }

    @Test
    void exactSixtyMinuteLeadAndOpeningAndClosingBoundariesAreAccepted() {
        LocalDate nextDay = NOW.toLocalDate().plusDays(1);
        assertThat(bookingService.create(request(
                3L, 1L, NOW.plusHours(1), NOW.plusHours(2), 1, null)).id()).isPositive();
        assertThat(bookingService.create(request(
                3L, 1L, nextDay.atTime(7, 0), nextDay.atTime(8, 0), 1, null)).id()).isPositive();
        assertThat(bookingService.create(request(
                3L, 1L, nextDay.atTime(20, 0), nextDay.atTime(21, 0), 1, null)).id()).isPositive();
    }

    @ParameterizedTest
    @ValueSource(strings = {"10:59,11:59", "06:30,07:30", "20:30,21:30"})
    void insufficientLeadOrOutsideLocationHoursReturnsRn03(String range) {
        String[] times = range.split(",");
        LocalDate date = NOW.toLocalDate().plusDays(times[0].equals("10:59") ? 0 : 1);
        LocalDateTime start = date.atTime(java.time.LocalTime.parse(times[0]));
        LocalDateTime end = date.atTime(java.time.LocalTime.parse(times[1]));

        assertRule("RN-03", () -> bookingService.create(request(3L, 1L, start, end, 1, null)));
    }

    @ParameterizedTest
    @CsvSource({"10,true", "11,false"})
    void roomCapacityBoundaryIsEnforced(int attendees, boolean accepted) {
        LocalDateTime start = NOW.plusDays(2).withHour(12);
        if (accepted) {
            assertThat(bookingService.create(
                    request(3L, 1L, start, start.plusHours(1), attendees, null)).id()).isPositive();
        } else {
            assertRule("RN-04", () -> bookingService.create(
                    request(3L, 1L, start, start.plusHours(1), attendees, null)));
        }
    }

    @Test
    void inactiveRoomAndSuspendedMemberCannotBook() {
        LocalDateTime start = NOW.plusDays(2).withHour(12);
        assertRule("RN-04", () -> bookingService.create(
                request(3L, 6L, start, start.plusHours(1), 1, null)));
        assertRule("RN-05", () -> bookingService.create(
                request(5L, 1L, start, start.plusHours(1), 1, null)));
    }

    @Test
    void planActiveBookingLimitIsEnforced() {
        for (int day = 2; day <= 4; day++) {
            LocalDateTime start = NOW.plusDays(day).withHour(12);
            bookingService.create(request(4L, 1L, start, start.plusHours(1), 1, null));
        }
        LocalDateTime overLimit = NOW.plusDays(5).withHour(12);

        assertRule("RN-06", () -> bookingService.create(
                request(4L, 1L, overLimit, overLimit.plusHours(1), 1, null)));
    }

    @ParameterizedTest
    @CsvSource({"1440,0.00", "1439,25000.00", "120,25000.00"})
    void cancellationAtTwentyFourHoursAndTwoHourBoundariesUsesCorrectFee(
            int leadMinutes, BigDecimal expectedFee) {
        setPlanWithoutIncludedHours();
        LocalDateTime start = NOW.plusMinutes(leadMinutes);
        var booking = bookingService.create(request(3L, 1L, start, start.plusHours(1), 1, null));

        var cancellation = bookingService.cancel(booking.id());

        assertThat(cancellation.cancellationFee()).isEqualByComparingTo(expectedFee);
    }

    @Test
    void cancellationBelowTwoHoursOrAfterStartReturnsRn08() {
        setPlanWithoutIncludedHours();
        LocalDateTime start = NOW.plusMinutes(119);
        var booking = bookingService.create(request(3L, 1L, start, start.plusHours(1), 1, null));
        assertRule("RN-08", () -> bookingService.cancel(booking.id()));

        LocalDateTime laterStart = NOW.plusDays(2).withHour(12);
        var startedBooking = bookingService.create(
                request(3L, 1L, laterStart, laterStart.plusHours(1), 1, null));
        setNow(laterStart);
        assertRule("RN-08", () -> bookingService.cancel(startedBooking.id()));
    }

    @Test
    void overageCostIsProratedAndServicePriceIsFrozen() {
        LocalDateTime firstStart = NOW.plusDays(2).withHour(10);
        var first = bookingService.create(
                request(1L, 1L, firstStart, firstStart.plusHours(5), 1, null));
        var second = bookingService.create(
                request(1L, 1L, firstStart.plusHours(5), firstStart.plusHours(10), 1, null));
        LocalDateTime thirdStart = firstStart.plusDays(1);
        var third = bookingService.create(request(
                1L, 1L, thirdStart, thirdStart.plusHours(1), 1, List.of(new ServiceSelection(1L, 2))));

        AdditionalService service = additionalServiceRepository.findById(1L).orElseThrow();
        service.setUnitPrice(new BigDecimal("20000.00"));
        additionalServiceRepository.saveAndFlush(service);
        var reloaded = bookingService.find(third.id());

        assertThat(first.roomCost()).isEqualByComparingTo("0.00");
        assertThat(second.roomCost()).isEqualByComparingTo("0.00");
        assertThat(reloaded.roomCost()).isEqualByComparingTo("45000.00");
        assertThat(reloaded.servicesCost()).isEqualByComparingTo("16000.00");
        assertThat(reloaded.totalCost()).isEqualByComparingTo("61000.00");
        assertThat(reloaded.services().getFirst().appliedUnitPrice()).isEqualByComparingTo("8000.00");
    }

    @Test
    void invalidStateTransitionReturnsRn09AndChangingServicesReturnsRn10() {
        LocalDateTime start = NOW.plusDays(2).withHour(12);
        var booking = bookingService.create(request(
                3L, 1L, start, start.plusHours(1), 1, List.of(new ServiceSelection(1L, 1))));
        bookingService.confirm(booking.id());

        assertRule("RN-10", () -> bookingService.addService(
                booking.id(), new com.coworkhub.presentation.dto.ApiDtos.BookingServiceRequest(2L, 1)));

        var cancelled = bookingService.create(request(
                1L, 2L, start.plusDays(1), start.plusDays(1).plusHours(1), 1, null));
        bookingService.cancel(cancelled.id());
        assertRule("RN-09", () -> bookingService.confirm(cancelled.id()));
    }

    @Test
    void confirmedFutureBookingCanBeCompleted() {
        LocalDateTime start = NOW.plusDays(2).withHour(12);
        var booking = bookingService.create(request(3L, 1L, start, start.plusHours(1), 1, null));
        bookingService.confirm(booking.id());

        assertThat(bookingService.complete(booking.id()).status()).isEqualTo(BookingStatus.COMPLETED);
    }

    private void setPlanWithoutIncludedHours() {
        MembershipPlan plan = planRepository.findById(3L).orElseThrow();
        plan.setIncludedHoursPerMonth(0);
        plan.setOverageDiscount(BigDecimal.ZERO);
        planRepository.save(plan);
    }

    private void setNow(LocalDateTime localDateTime) {
        when(clock.instant()).thenReturn(localDateTime.atZone(ZONE).toInstant());
        when(clock.getZone()).thenReturn(ZONE);
    }

    private BookingCreateRequest request(
            Long memberId, Long roomId, LocalDateTime start, LocalDateTime end, int attendees,
            List<ServiceSelection> services) {
        return new BookingCreateRequest(memberId, roomId, start, end, attendees, services);
    }

    private void assertRule(String code, org.assertj.core.api.ThrowableAssert.ThrowingCallable operation) {
        assertThatThrownBy(operation)
                .isInstanceOfSatisfying(RuleViolationException.class,
                        exception -> assertThat(exception.getCodigo()).isEqualTo(code));
    }
}
