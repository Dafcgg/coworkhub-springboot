package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.InvalidRequestException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.AvailabilityService;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.EquipmentRepository;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.presentation.dto.ApiDtos.EquipmentResponse;
import com.coworkhub.presentation.dto.ApiDtos.RoomResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AvailabilityServiceImpl implements AvailabilityService {

    private static final Set<BookingStatus> ACTIVE_STATUSES =
            Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final LocationRepository locationRepository;
    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final EquipmentRepository equipmentRepository;

    public AvailabilityServiceImpl(
            LocationRepository locationRepository,
            RoomRepository roomRepository,
            BookingRepository bookingRepository,
            EquipmentRepository equipmentRepository) {
        this.locationRepository = locationRepository;
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.equipmentRepository = equipmentRepository;
    }

    @Override
    public List<RoomResponse> findAvailable(
            Long locationId, LocalDate date, LocalTime from, LocalTime to, Integer minCapacity, List<Long> equipmentIds) {
        if (!locationRepository.existsById(locationId)) {
            throw new ResourceNotFoundException("Sede no encontrada");
        }
        if (!from.isBefore(to)) {
            throw new InvalidRequestException("VALIDATION", "La hora de inicio debe ser anterior a la hora de fin");
        }
        Set<Long> requiredEquipment = equipmentIds == null ? Set.of() : equipmentIds.stream().collect(Collectors.toSet());
        if (!requiredEquipment.isEmpty()
                && equipmentRepository.findAllById(requiredEquipment).size() != requiredEquipment.size()) {
            throw new ResourceNotFoundException("Uno o más equipamientos no existen");
        }
        LocalDateTime start = date.atTime(from);
        LocalDateTime end = date.atTime(to);
        Set<Long> occupiedRoomIds = Set.copyOf(bookingRepository.findOccupiedRoomIds(
                locationId, ACTIVE_STATUSES, start, end));
        return roomRepository.findByLocationIdAndActiveTrue(locationId).stream()
                .filter(room -> !occupiedRoomIds.contains(room.getId()))
                .filter(room -> minCapacity == null || room.getCapacity() >= minCapacity)
                .filter(room -> room.getEquipments().stream()
                        .map(equipment -> equipment.getId())
                        .collect(Collectors.toSet())
                        .containsAll(requiredEquipment))
                .map(this::toResponse)
                .toList();
    }

    private RoomResponse toResponse(Room room) {
        List<EquipmentResponse> equipment = room.getEquipments().stream()
                .map(value -> new EquipmentResponse(value.getId(), value.getName()))
                .toList();
        return new RoomResponse(
                room.getId(), room.getName(), room.getType(), room.getCapacity(), room.getHourlyRate(),
                room.getActive(), room.getLocation().getId(), room.getLocation().getName(), equipment);
    }
}
