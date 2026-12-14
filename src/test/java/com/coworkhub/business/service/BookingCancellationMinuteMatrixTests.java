package com.coworkhub.business.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.presentation.dto.ApiDtos.BookingCreateRequest;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.stream.IntStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class BookingCancellationMinuteMatrixTests {

    private static final ZoneId ZONE = ZoneId.of("America/Bogota");
    private static final LocalDateTime BOOKING_START = LocalDateTime.of(2040, 1, 16, 10, 0);

    @Autowired
    private BookingService bookingService;

    @Autowired
    private MembershipPlanRepository planRepository;

    @MockitoBean(name = "appClock")
    private Clock clock;

    static IntStream cancellationLeadMinutes() {
        return IntStream.rangeClosed(120, 1440);
    }

    @ParameterizedTest(name = "cancellation lead time {0} minutes")
    @MethodSource("cancellationLeadMinutes")
    void everyMinuteFromTwoHoursThroughTwentyFourHoursUsesTheCorrectFee(int leadMinutes) {
        LocalDateTime now = BOOKING_START.minusMinutes(leadMinutes);
        when(clock.instant()).thenReturn(now.atZone(ZONE).toInstant());
        when(clock.getZone()).thenReturn(ZONE);

        MembershipPlan plan = planRepository.findById(3L).orElseThrow();
        plan.setIncludedHoursPerMonth(0);
        plan.setOverageDiscount(BigDecimal.ZERO);
        planRepository.saveAndFlush(plan);

        var booking = bookingService.create(new BookingCreateRequest(
                3L, 1L, BOOKING_START, BOOKING_START.plusHours(1), 1, null));
        var cancellation = bookingService.cancel(booking.id());
        BigDecimal expectedFee = leadMinutes == 1440
                ? BigDecimal.ZERO
                : new BigDecimal("25000.00");

        assertThat(cancellation.cancellationFee())
                .as("fee for %d minutes of notice", leadMinutes)
                .isEqualByComparingTo(expectedFee);
    }
}
