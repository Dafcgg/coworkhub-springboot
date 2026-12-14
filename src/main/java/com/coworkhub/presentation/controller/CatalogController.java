package com.coworkhub.presentation.controller;

import com.coworkhub.business.service.CatalogService;
import com.coworkhub.presentation.dto.ApiDtos.EquipmentRequest;
import com.coworkhub.presentation.dto.ApiDtos.EquipmentResponse;
import com.coworkhub.presentation.dto.ApiDtos.LocationRequest;
import com.coworkhub.presentation.dto.ApiDtos.LocationResponse;
import com.coworkhub.presentation.dto.ApiDtos.PlanRequest;
import com.coworkhub.presentation.dto.ApiDtos.PlanResponse;
import com.coworkhub.presentation.dto.ApiDtos.RoomRequest;
import com.coworkhub.presentation.dto.ApiDtos.RoomResponse;
import com.coworkhub.presentation.dto.ApiDtos.ServiceRequest;
import com.coworkhub.presentation.dto.ApiDtos.ServiceResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Catalogs", description = "Consulta de catálogos y mantenimiento exclusivo de ADMIN")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/sedes")
    public List<LocationResponse> locations() {
        return catalogService.locations();
    }

    @GetMapping("/sedes/{id}")
    public LocationResponse location(@PathVariable Long id) {
        return catalogService.location(id);
    }

    @PostMapping("/sedes")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<LocationResponse> createLocation(@Valid @RequestBody LocationRequest request) {
        LocationResponse response = catalogService.createLocation(request);
        return ResponseEntity.created(URI.create("/api/sedes/" + response.id())).body(response);
    }

    @PutMapping("/sedes/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public LocationResponse updateLocation(@PathVariable Long id, @Valid @RequestBody LocationRequest request) {
        return catalogService.updateLocation(id, request);
    }

    @DeleteMapping("/sedes/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteLocation(@PathVariable Long id) {
        catalogService.deleteLocation(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/salas")
    public List<RoomResponse> rooms(@RequestParam(required = false) Long sedeId) {
        return catalogService.rooms(sedeId);
    }

    @GetMapping("/salas/{id}")
    public RoomResponse room(@PathVariable Long id) {
        return catalogService.room(id);
    }

    @PostMapping("/salas")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RoomResponse> createRoom(@Valid @RequestBody RoomRequest request) {
        RoomResponse response = catalogService.createRoom(request);
        return ResponseEntity.created(URI.create("/api/salas/" + response.id())).body(response);
    }

    @PutMapping("/salas/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public RoomResponse updateRoom(@PathVariable Long id, @Valid @RequestBody RoomRequest request) {
        return catalogService.updateRoom(id, request);
    }

    @DeleteMapping("/salas/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteRoom(@PathVariable Long id) {
        catalogService.deleteRoom(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/equipamientos")
    public List<EquipmentResponse> equipment() {
        return catalogService.equipment();
    }

    @GetMapping("/equipamientos/{id}")
    public EquipmentResponse equipment(@PathVariable Long id) {
        return catalogService.equipment(id);
    }

    @PostMapping("/equipamientos")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EquipmentResponse> createEquipment(@Valid @RequestBody EquipmentRequest request) {
        EquipmentResponse response = catalogService.createEquipment(request);
        return ResponseEntity.created(URI.create("/api/equipamientos/" + response.id())).body(response);
    }

    @PutMapping("/equipamientos/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public EquipmentResponse updateEquipment(@PathVariable Long id, @Valid @RequestBody EquipmentRequest request) {
        return catalogService.updateEquipment(id, request);
    }

    @DeleteMapping("/equipamientos/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteEquipment(@PathVariable Long id) {
        catalogService.deleteEquipment(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/servicios-adicionales")
    public List<ServiceResponse> services() {
        return catalogService.services();
    }

    @GetMapping("/servicios-adicionales/{id}")
    public ServiceResponse service(@PathVariable Long id) {
        return catalogService.service(id);
    }

    @PostMapping("/servicios-adicionales")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceResponse> createService(@Valid @RequestBody ServiceRequest request) {
        ServiceResponse response = catalogService.createService(request);
        return ResponseEntity.created(URI.create("/api/servicios-adicionales/" + response.id())).body(response);
    }

    @PutMapping("/servicios-adicionales/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ServiceResponse updateService(@PathVariable Long id, @Valid @RequestBody ServiceRequest request) {
        return catalogService.updateService(id, request);
    }

    @DeleteMapping("/servicios-adicionales/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteService(@PathVariable Long id) {
        catalogService.deleteService(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/planes")
    public List<PlanResponse> plans() {
        return catalogService.plans();
    }

    @GetMapping("/planes/{id}")
    public PlanResponse plan(@PathVariable Long id) {
        return catalogService.plan(id);
    }

    @PostMapping("/planes")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PlanResponse> createPlan(@Valid @RequestBody PlanRequest request) {
        PlanResponse response = catalogService.createPlan(request);
        return ResponseEntity.created(URI.create("/api/planes/" + response.id())).body(response);
    }

    @PutMapping("/planes/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public PlanResponse updatePlan(@PathVariable Long id, @Valid @RequestBody PlanRequest request) {
        return catalogService.updatePlan(id, request);
    }

    @DeleteMapping("/planes/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deletePlan(@PathVariable Long id) {
        catalogService.deletePlan(id);
        return ResponseEntity.ok().build();
    }
}
