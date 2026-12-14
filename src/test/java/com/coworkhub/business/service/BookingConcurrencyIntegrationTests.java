package com.coworkhub.business.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class BookingConcurrencyIntegrationTests {

    private static final int REQUEST_COUNT = 8;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Clock clock;

    @Test
    void simultaneousRequestsForOneRoomAndTimeCreateExactlyOneBooking() throws Exception {
        String token = loginAsAdmin();
        LocalDate day = LocalDate.now(clock).plusDays(40);
        LocalDateTime start = day.atTime(10, 0);
        String payload = """
                {"memberId":3,"roomId":1,"startTime":"%s","endTime":"%s","attendees":4,"services":[]}
                """.formatted(start, start.plusHours(1));
        CountDownLatch ready = new CountDownLatch(REQUEST_COUNT);
        CountDownLatch startTogether = new CountDownLatch(1);
        List<Future<MvcResult>> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT)) {
            for (int i = 0; i < REQUEST_COUNT; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    if (!startTogether.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Concurrent start was not released");
                    }
                    return mockMvc.perform(post("/api/reservas")
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                            .andReturn();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            startTogether.countDown();

            List<MvcResult> responses = new ArrayList<>();
            for (Future<MvcResult> result : results) {
                responses.add(result.get(30, TimeUnit.SECONDS));
            }
            assertThat(responses.stream()
                    .filter(response -> response.getResponse().getStatus() == 201))
                    .hasSize(1);
            List<MvcResult> conflicts = responses.stream()
                    .filter(response -> response.getResponse().getStatus() == 409)
                    .toList();
            assertThat(conflicts).hasSize(REQUEST_COUNT - 1);
            for (MvcResult conflict : conflicts) {
                String code = JsonPath.read(conflict.getResponse().getContentAsString(), "$.codigo");
                assertThat(code).isEqualTo("RN-01");
            }
        }
    }

    private String loginAsAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"CoWorkHub123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }
}
