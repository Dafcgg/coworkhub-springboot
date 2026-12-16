package com.coworkhub.presentation.controller;

import com.coworkhub.business.service.BookingService;
import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.presentation.dto.ApiDtos.BookingCreateRequest;
import com.coworkhub.presentation.dto.ApiDtos.BookingResponse;
import com.coworkhub.presentation.dto.ApiDtos.BookingServiceRequest;
import com.coworkhub.presentation.dto.ApiDtos.CancellationResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservas")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Bookings", description = "Creación, consulta y ciclo de vida de reservas")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @Operation(
            summary = "Crear reserva",
            description = "Aplica las reglas de horario, capacidad, consumo mensual y concurrencia.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(examples = @ExampleObject(
                    value = "{\"memberId\":1,\"roomId\":1,\"startTime\":\"2030-06-03T10:00:00\","
                            + "\"endTime\":\"2030-06-03T11:00:00\",\"attendees\":2,"
                            + "\"services\":[{\"serviceId\":1,\"quantity\":2}]}"))))
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.canAccessMemberOrMissing(authentication, #p0.memberId()))")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingCreateRequest request) {
        BookingResponse response = bookingService.create(request);
        return ResponseEntity.created(URI.create("/api/reservas/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.canAccessBookingOrMissing(authentication, #p0))")
    public BookingResponse find(@PathVariable Long id) {
        return bookingService.find(id);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.isMemberOwner(authentication, #p0))")
    public List<BookingResponse> findBookings(
            @RequestParam(required = false) Long miembroId,
            @RequestParam(required = false) Long salaId,
            @RequestParam(required = false) LocalDate fecha,
            @RequestParam(required = false) BookingStatus estado) {
        return bookingService.findBookings(miembroId, salaId, fecha, estado);
    }

    @PostMapping("/{id}/servicios")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.canAccessBookingOrMissing(authentication, #p0))")
    public BookingResponse addService(
            @PathVariable Long id, @Valid @RequestBody BookingServiceRequest request) {
        return bookingService.addService(id, request);
    }

    @DeleteMapping("/{id}/servicios/{servicioId}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.canAccessBookingOrMissing(authentication, #p0))")
    public BookingResponse removeService(@PathVariable Long id, @PathVariable Long servicioId) {
        return bookingService.removeService(id, servicioId);
    }

    @PostMapping("/{id}/confirmar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public BookingResponse confirm(@PathVariable Long id) {
        return bookingService.confirm(id);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.canAccessBookingOrMissing(authentication, #p0))")
    public CancellationResponse cancel(@PathVariable Long id) {
        return bookingService.cancel(id);
    }

    @PostMapping("/{id}/completar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public BookingResponse complete(@PathVariable Long id) {
        return bookingService.complete(id);
    }
}
