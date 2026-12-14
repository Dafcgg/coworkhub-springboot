package com.coworkhub.presentation.controller;

import com.coworkhub.business.service.AvailabilityService;
import com.coworkhub.presentation.dto.ApiDtos.RoomResponse;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/disponibilidad")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Availability", description = "Consulta de disponibilidad de salas")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping
    public List<RoomResponse> findAvailable(
            @RequestParam Long sedeId,
            @RequestParam LocalDate fecha,
            @RequestParam LocalTime horaInicio,
            @RequestParam LocalTime horaFin,
            @RequestParam(required = false) Integer capacidadMinima,
            @RequestParam(required = false) List<Long> equipamientoIds) {
        return availabilityService.findAvailable(
                sedeId, fecha, horaInicio, horaFin, capacidadMinima, equipamientoIds);
    }
}
