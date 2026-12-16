package com.coworkhub.business.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AcceptanceScenarioTests {

    private static final ZoneId ZONE = ZoneId.of("America/Bogota");
    private static final LocalDateTime NOW = LocalDateTime.of(2040, 1, 15, 10, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MembershipPlanRepository planRepository;

    @MockitoBean(name = "appClock")
    private Clock clock;

    @BeforeEach
    void setFixedClock() {
        whenClockIs(NOW);
    }

    @Test
    void scenario01CreatesBookingWithTwoServicesAndCalculatedCost() throws Exception {
        MvcResult result = bookingRequest(adminToken(), 3, 1,
                NOW.plusDays(2).withHour(10), NOW.plusDays(2).withHour(11),
                "[{\"serviceId\":1,\"quantity\":2},{\"serviceId\":2,\"quantity\":1}]")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.services.length()").value(2))
                .andExpect(jsonPath("$.roomCost").value(0.0))
                .andExpect(jsonPath("$.servicesCost").value(51000.0))
                .andExpect(jsonPath("$.totalCost").value(51000.0))
                .andReturn();
        Object id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(id).isNotNull();
    }

    @Test
    void scenario02OverlappingBookingReturnsConflictRn01() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(10);
        bookingRequest(token, 3, 1, start, start.plusHours(1), "[]").andExpect(status().isCreated());

        bookingRequest(token, 3, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-01"));
    }

    @Test
    void scenario03AdjacentBookingsAreAccepted() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(10);
        bookingRequest(token, 3, 1, start, start.plusHours(1), "[]").andExpect(status().isCreated());

        bookingRequest(token, 3, 1, start.plusHours(1), start.plusHours(2), "[]")
                .andExpect(status().isCreated());
    }

    @Test
    void scenario04InvalidDurationAndOutsideHoursReturnConflict() throws Exception {
        String token = adminToken();
        LocalDate day = NOW.toLocalDate().plusDays(2);
        bookingRequest(token, 3, 1, day.atTime(10, 0), day.atTime(10, 45), "[]")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-02"));
        bookingRequest(token, 3, 1, day.atTime(21, 0), day.atTime(22, 0), "[]")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-03"));
    }

    @Test
    void roomCapacitySuspendedMemberAndPlanBookingLimitReturnConflictEnvelopes() throws Exception {
        String token = adminToken();
        LocalDate day = NOW.toLocalDate().plusDays(2);
        LocalDateTime start = day.atTime(10, 0);

        assertErrorEnvelope(bookingRequest(token, 3, 3, start, start.plusHours(1), "[]")
                .andReturn(), 409, "RN-04");
        assertErrorEnvelope(bookingRequest(token, 3, 6, start, start.plusHours(1), "[]")
                .andReturn(), 409, "RN-04");
        assertErrorEnvelope(bookingRequest(token, 5, 1, start, start.plusHours(1), "[]")
                .andReturn(), 409, "RN-05");

        for (long roomId : new long[] {1, 2, 4}) {
            bookingRequest(token, 4, roomId, start, start.plusHours(1), "[]")
                    .andExpect(status().isCreated());
        }
        assertErrorEnvelope(bookingRequest(token, 4, 5, start, start.plusHours(1), "[]")
                .andReturn(), 409, "RN-06");
    }

    @Test
    void scenario05CancellationAtThirtyHoursHasNoFee() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusHours(30);
        MvcResult created = bookingRequest(token, 3, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isCreated())
                .andReturn();
        long id = bookingId(created);

        mockMvc.perform(get("/api/miembros/3/consumo?mes=2040-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usedHours").value(1.0))
                .andExpect(jsonPath("$.remainingHours").value(49.0));

        mockMvc.perform(post("/api/reservas/{id}/cancelar", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancellationFee").value(0.0));

        mockMvc.perform(get("/api/miembros/3/consumo?mes=2040-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usedHours").value(0.0))
                .andExpect(jsonPath("$.remainingHours").value(50.0));
    }

    @Test
    void scenario06CancellationAtFiveHoursChargesHalfRoomCost() throws Exception {
        setPlanWithoutIncludedHours();
        String token = adminToken();
        LocalDateTime start = NOW.plusHours(5);
        MvcResult created = bookingRequest(token, 3, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isCreated())
                .andReturn();
        long id = bookingId(created);

        mockMvc.perform(post("/api/reservas/{id}/cancelar", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancellationFee").value(25000.0));
    }

    @Test
    void scenario07CancellationAtOneHourIsRejected() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusHours(1);
        MvcResult created = bookingRequest(token, 3, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isCreated())
                .andReturn();
        long id = bookingId(created);

        mockMvc.perform(post("/api/reservas/{id}/cancelar", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-08"));
    }

    @Test
    void scenario08CancelledBookingCannotBeConfirmed() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(10);
        MvcResult created = bookingRequest(token, 3, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isCreated())
                .andReturn();
        long id = bookingId(created);
        mockMvc.perform(post("/api/reservas/{id}/cancelar", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/reservas/{id}/confirmar", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-09"));
    }

    @Test
    void scenario09MemberCannotReadAnotherMembersBooking() throws Exception {
        String admin = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(10);
        MvcResult created = bookingRequest(admin, 2, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isCreated())
                .andReturn();
        long id = bookingId(created);

        mockMvc.perform(get("/api/reservas/{id}", id).header("Authorization", "Bearer " + tokenFor("ana")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));

        String ana = tokenFor("ana");
        mockMvc.perform(post("/api/reservas/{id}/cancelar", id).header("Authorization", "Bearer " + ana))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));
        mockMvc.perform(get("/api/miembros/2/consumo?mes=2040-01").header("Authorization", "Bearer " + ana))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));
        mockMvc.perform(get("/api/reservas/999999").header("Authorization", "Bearer " + ana))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NOT_FOUND"));
        mockMvc.perform(get("/api/miembros/999999").header("Authorization", "Bearer " + ana))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NOT_FOUND"));
    }

    @Test
    void scenario10ProtectedEndpointRejectsMissingAndTamperedTokens() throws Exception {
        mockMvc.perform(get("/api/sedes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));

        String token = adminToken();
        char replacement = token.charAt(token.length() - 1) == 'a' ? 'b' : 'a';
        mockMvc.perform(get("/api/sedes").header("Authorization",
                        "Bearer " + token.substring(0, token.length() - 1) + replacement))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));
    }

    @Test
    void scenario11CannotDeleteRoomWithBookings() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(10);
        bookingRequest(token, 3, 1, start, start.plusHours(1), "[]").andExpect(status().isCreated());

        mockMvc.perform(delete("/api/salas/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-12"));
    }

    @Test
    void scenario12LocationWithoutNameReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/sedes")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","city":"Bogotá","address":"Calle 1",
                                 "openingTime":"08:00:00","closingTime":"18:00:00"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void scenario14SuspendedMemberFilterReturnsOnlySuspendedMembers() throws Exception {
        mockMvc.perform(get("/api/miembros?estado=SUSPENDED")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("SUSPENDED"));
    }

    @Test
    void bookingFiltersWorkWithOptionalNullParameters() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(10);
        bookingRequest(token, 3, 1, start, start.plusHours(1), "[]").andExpect(status().isCreated());

        mockMvc.perform(get("/api/reservas").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/reservas?estado=PENDING").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status")
                        .value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("PENDING"))));
        mockMvc.perform(get("/api/reservas?salaId=1&fecha=2040-01-17")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void dateTimeAndYearMonthQueryParametersBindThroughHttp() throws Exception {
        String token = adminToken();

        mockMvc.perform(get("/api/disponibilidad?sedeId=1&fecha=2030-06-03&horaInicio=10:00:00&horaFin=11:00:00")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/reservas?salaId=1&fecha=2030-06-03")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/miembros/1/consumo?mes=2030-06")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2030-06"));
    }

    @Test
    void duplicateResourcesAndDeletingUsedCatalogsReturnConflict() throws Exception {
        String token = adminToken();
        mockMvc.perform(post("/api/equipamientos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Proyector 4K\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-11"));
        mockMvc.perform(post("/api/miembros")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentNumber":"1001001001","fullName":"Duplicado",
                                 "email":"duplicado@example.com","planId":1,
                                 "username":"usuario-nuevo","password":"ClavePrueba123"}
                                """))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/servicios-adicionales/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/sedes/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-12"));
        mockMvc.perform(delete("/api/planes/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-12"));
    }

    @Test
    void servicesCanOnlyBeChangedWhileBookingIsPendingAndKeepAppliedPrice() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(10);
        MvcResult created = bookingRequest(token, 3, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isCreated())
                .andReturn();
        long id = bookingId(created);

        mockMvc.perform(post("/api/reservas/{id}/servicios", id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\":1,\"quantity\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicesCost").value(16000.0))
                .andExpect(jsonPath("$.services[0].appliedUnitPrice").value(8000.0));
        mockMvc.perform(delete("/api/reservas/{id}/servicios/{serviceId}", id, 1)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicesCost").value(0.0));

        mockMvc.perform(post("/api/reservas/{id}/confirmar", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/reservas/{id}/servicios", id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\":1,\"quantity\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-10"));
        mockMvc.perform(delete("/api/reservas/{id}/servicios/{serviceId}", id, 1)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-10"));
    }

    @Test
    void confirmedFutureBookingCanBeCompletedThroughHttp() throws Exception {
        String token = adminToken();
        LocalDateTime start = NOW.plusDays(2).withHour(12);
        long id = bookingId(bookingRequest(token, 3, 1, start, start.plusHours(1), "[]")
                .andExpect(status().isCreated())
                .andReturn());

        mockMvc.perform(post("/api/reservas/{id}/confirmar", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        mockMvc.perform(post("/api/reservas/{id}/completar", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    private ResultActions bookingRequest(
            String token, long memberId, long roomId, LocalDateTime start, LocalDateTime end, String services)
            throws Exception {
        return mockMvc.perform(post("/api/reservas")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"memberId":%d,"roomId":%d,"startTime":"%s","endTime":"%s",
                         "attendees":2,"services":%s}
                        """.formatted(memberId, roomId, start, end, services)));
    }

    private String adminToken() throws Exception {
        return tokenFor("admin");
    }

    private long bookingId(MvcResult result) throws Exception {
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private void assertErrorEnvelope(MvcResult result, int status, String code) throws Exception {
        assertThat(result.getResponse().getStatus()).isEqualTo(status);
        Object body = JsonPath.parse(result.getResponse().getContentAsString()).read("$");
        assertThat(body).isInstanceOf(Map.class);
        Map<?, ?> error = (Map<?, ?>) body;
        assertThat(error.keySet().stream().map(Object::toString).toList())
                .containsExactlyInAnyOrder("error", "codigo", "timestamp");
        assertThat(error.get("error")).isInstanceOf(String.class);
        assertThat(error.get("codigo")).isEqualTo(code);
        assertThat(error.get("timestamp")).isInstanceOf(String.class);
    }

    private String tokenFor(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"CoWorkHub123!"}
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private void setPlanWithoutIncludedHours() {
        MembershipPlan plan = planRepository.findById(3L).orElseThrow();
        plan.setIncludedHoursPerMonth(0);
        plan.setOverageDiscount(BigDecimal.ZERO);
        planRepository.save(plan);
    }

    private void whenClockIs(LocalDateTime localDateTime) {
        org.mockito.Mockito.when(clock.instant()).thenReturn(localDateTime.atZone(ZONE).toInstant());
        org.mockito.Mockito.when(clock.getZone()).thenReturn(ZONE);
    }
}
