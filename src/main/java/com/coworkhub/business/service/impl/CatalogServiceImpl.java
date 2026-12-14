package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.DuplicateResourceException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.exception.RuleViolationException;
import com.coworkhub.business.service.CatalogService;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.BookingItemRepository;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.EquipmentRepository;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.persistence.repository.RoomRepository;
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
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CatalogServiceImpl implements CatalogService {

    private final LocationRepository locationRepository;
    private final RoomRepository roomRepository;
    private final EquipmentRepository equipmentRepository;
    private final AdditionalServiceRepository serviceRepository;
    private final MembershipPlanRepository planRepository;
    private final MemberRepository memberRepository;
    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;

    public CatalogServiceImpl(
            LocationRepository locationRepository,
            RoomRepository roomRepository,
            EquipmentRepository equipmentRepository,
            AdditionalServiceRepository serviceRepository,
            MembershipPlanRepository planRepository,
            MemberRepository memberRepository,
            BookingRepository bookingRepository,
            BookingItemRepository bookingItemRepository) {
        this.locationRepository = locationRepository;
        this.roomRepository = roomRepository;
        this.equipmentRepository = equipmentRepository;
        this.serviceRepository = serviceRepository;
        this.planRepository = planRepository;
        this.memberRepository = memberRepository;
        this.bookingRepository = bookingRepository;
        this.bookingItemRepository = bookingItemRepository;
    }

    @Override
    public List<LocationResponse> locations() {
        return locationRepository.findAll().stream().map(this::toLocationResponse).toList();
    }

    @Override
    public LocationResponse location(Long id) {
        return toLocationResponse(findLocation(id));
    }

    @Override
    @Transactional
    public LocationResponse createLocation(LocationRequest request) {
        if (locationRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new DuplicateResourceException("Ya existe una sede con ese nombre");
        }
        Location location = new Location(
                request.name().trim(), request.city().trim(), request.address().trim(),
                request.openingTime(), request.closingTime());
        return toLocationResponse(locationRepository.save(location));
    }

    @Override
    @Transactional
    public LocationResponse updateLocation(Long id, LocationRequest request) {
        Location location = findLocation(id);
        if (locationRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw new DuplicateResourceException("Ya existe una sede con ese nombre");
        }
        location.setName(request.name().trim());
        location.setCity(request.city().trim());
        location.setAddress(request.address().trim());
        location.setOpeningTime(request.openingTime());
        location.setClosingTime(request.closingTime());
        return toLocationResponse(locationRepository.save(location));
    }

    @Override
    @Transactional
    public void deleteLocation(Long id) {
        Location location = findLocation(id);
        if (roomRepository.existsByLocationId(id)) {
            throw new RuleViolationException("RN-12", "No se puede eliminar una sede que tiene salas");
        }
        locationRepository.delete(location);
    }

    @Override
    public List<RoomResponse> rooms(Long locationId) {
        List<Room> rooms = locationId == null
                ? roomRepository.findAll()
                : roomRepository.findByLocationId(locationId);
        return rooms.stream().map(this::toRoomResponse).toList();
    }

    @Override
    public RoomResponse room(Long id) {
        return toRoomResponse(findRoom(id));
    }

    @Override
    @Transactional
    public RoomResponse createRoom(RoomRequest request) {
        Location location = findLocation(request.locationId());
        ensureRoomNameAvailable(location.getId(), request.name(), null);
        Room room = new Room(
                request.name().trim(), request.type(), request.capacity(), request.hourlyRate(),
                request.active(), location);
        room.setEquipments(resolveEquipment(request.equipmentIds()));
        return toRoomResponse(roomRepository.save(room));
    }

    @Override
    @Transactional
    public RoomResponse updateRoom(Long id, RoomRequest request) {
        Room room = findRoom(id);
        Location location = findLocation(request.locationId());
        ensureRoomNameAvailable(location.getId(), request.name(), id);
        room.setName(request.name().trim());
        room.setType(request.type());
        room.setCapacity(request.capacity());
        room.setHourlyRate(request.hourlyRate());
        room.setActive(request.active());
        room.setLocation(location);
        room.setEquipments(resolveEquipment(request.equipmentIds()));
        return toRoomResponse(roomRepository.save(room));
    }

    @Override
    @Transactional
    public void deleteRoom(Long id) {
        Room room = findRoom(id);
        if (bookingRepository.existsByRoomId(id)) {
            throw new RuleViolationException("RN-12", "No se puede eliminar una sala que tiene reservas");
        }
        roomRepository.delete(room);
    }

    @Override
    public List<EquipmentResponse> equipment() {
        return equipmentRepository.findAll().stream().map(this::toEquipmentResponse).toList();
    }

    @Override
    public EquipmentResponse equipment(Long id) {
        return toEquipmentResponse(equipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipamiento no encontrado")));
    }

    @Override
    @Transactional
    public EquipmentResponse createEquipment(EquipmentRequest request) {
        ensureEquipmentNameAvailable(request.name(), null);
        return toEquipmentResponse(equipmentRepository.save(new Equipment(request.name().trim())));
    }

    @Override
    @Transactional
    public EquipmentResponse updateEquipment(Long id, EquipmentRequest request) {
        Equipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipamiento no encontrado"));
        ensureEquipmentNameAvailable(request.name(), id);
        equipment.setName(request.name().trim());
        return toEquipmentResponse(equipmentRepository.save(equipment));
    }

    @Override
    @Transactional
    public void deleteEquipment(Long id) {
        Equipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipamiento no encontrado"));
        if (roomRepository.existsByEquipmentsId(id)) {
            throw new RuleViolationException("RN-12", "No se puede eliminar equipamiento asignado a salas");
        }
        equipmentRepository.delete(equipment);
    }

    @Override
    public List<ServiceResponse> services() {
        return serviceRepository.findAll().stream().map(this::toServiceResponse).toList();
    }

    @Override
    public ServiceResponse service(Long id) {
        return toServiceResponse(serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Servicio adicional no encontrado")));
    }

    @Override
    @Transactional
    public ServiceResponse createService(ServiceRequest request) {
        ensureServiceNameAvailable(request.name(), null);
        return toServiceResponse(serviceRepository.save(
                new AdditionalService(request.name().trim(), request.unitPrice())));
    }

    @Override
    @Transactional
    public ServiceResponse updateService(Long id, ServiceRequest request) {
        AdditionalService service = serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Servicio adicional no encontrado"));
        ensureServiceNameAvailable(request.name(), id);
        service.setName(request.name().trim());
        service.setUnitPrice(request.unitPrice());
        return toServiceResponse(serviceRepository.save(service));
    }

    @Override
    @Transactional
    public void deleteService(Long id) {
        AdditionalService service = serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Servicio adicional no encontrado"));
        if (bookingItemRepository.existsByServiceId(id)) {
            throw new RuleViolationException("RN-12", "No se puede eliminar un servicio utilizado en reservas");
        }
        serviceRepository.delete(service);
    }

    @Override
    public List<PlanResponse> plans() {
        return planRepository.findAll().stream().map(this::toPlanResponse).toList();
    }

    @Override
    public PlanResponse plan(Long id) {
        return toPlanResponse(findPlan(id));
    }

    @Override
    @Transactional
    public PlanResponse createPlan(PlanRequest request) {
        ensurePlanNameAvailable(request.name(), null);
        MembershipPlan plan = new MembershipPlan(
                request.name().trim(), request.includedHoursPerMonth(),
                request.overageDiscount(), request.maxActiveBookings());
        return toPlanResponse(planRepository.save(plan));
    }

    @Override
    @Transactional
    public PlanResponse updatePlan(Long id, PlanRequest request) {
        MembershipPlan plan = findPlan(id);
        ensurePlanNameAvailable(request.name(), id);
        plan.setName(request.name().trim());
        plan.setIncludedHoursPerMonth(request.includedHoursPerMonth());
        plan.setOverageDiscount(request.overageDiscount());
        plan.setMaxActiveBookings(request.maxActiveBookings());
        return toPlanResponse(planRepository.save(plan));
    }

    @Override
    @Transactional
    public void deletePlan(Long id) {
        MembershipPlan plan = findPlan(id);
        if (memberRepository.existsByPlanId(id)) {
            throw new RuleViolationException("RN-12", "No se puede eliminar un plan asignado a miembros");
        }
        planRepository.delete(plan);
    }

    private Location findLocation(Long id) {
        return locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sede no encontrada"));
    }

    private Room findRoom(Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sala no encontrada"));
    }

    private MembershipPlan findPlan(Long id) {
        return planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Plan no encontrado"));
    }

    private Set<Equipment> resolveEquipment(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        Set<Long> uniqueIds = ids.stream().collect(Collectors.toSet());
        List<Equipment> equipment = equipmentRepository.findAllById(uniqueIds);
        if (equipment.size() != uniqueIds.size()) {
            throw new ResourceNotFoundException("Uno o más equipamientos no existen");
        }
        return equipment.stream().collect(Collectors.toSet());
    }

    private void ensureRoomNameAvailable(Long locationId, String name, Long id) {
        boolean exists = id == null
                ? roomRepository.existsByLocationIdAndNameIgnoreCase(locationId, name.trim())
                : roomRepository.existsByLocationIdAndNameIgnoreCaseAndIdNot(locationId, name.trim(), id);
        if (exists) {
            throw new DuplicateResourceException("Ya existe una sala con ese nombre en la sede");
        }
    }

    private void ensureEquipmentNameAvailable(String name, Long id) {
        boolean exists = id == null
                ? equipmentRepository.existsByNameIgnoreCase(name.trim())
                : equipmentRepository.existsByNameIgnoreCaseAndIdNot(name.trim(), id);
        if (exists) {
            throw new DuplicateResourceException("Ya existe equipamiento con ese nombre");
        }
    }

    private void ensureServiceNameAvailable(String name, Long id) {
        boolean exists = id == null
                ? serviceRepository.existsByNameIgnoreCase(name.trim())
                : serviceRepository.existsByNameIgnoreCaseAndIdNot(name.trim(), id);
        if (exists) {
            throw new DuplicateResourceException("Ya existe un servicio adicional con ese nombre");
        }
    }

    private void ensurePlanNameAvailable(String name, Long id) {
        boolean exists = id == null
                ? planRepository.existsByNameIgnoreCase(name.trim())
                : planRepository.existsByNameIgnoreCaseAndIdNot(name.trim(), id);
        if (exists) {
            throw new DuplicateResourceException("Ya existe un plan con ese nombre");
        }
    }

    private LocationResponse toLocationResponse(Location location) {
        return new LocationResponse(
                location.getId(), location.getName(), location.getCity(), location.getAddress(),
                location.getOpeningTime(), location.getClosingTime());
    }

    private EquipmentResponse toEquipmentResponse(Equipment equipment) {
        return new EquipmentResponse(equipment.getId(), equipment.getName());
    }

    private ServiceResponse toServiceResponse(AdditionalService service) {
        return new ServiceResponse(service.getId(), service.getName(), service.getUnitPrice());
    }

    private PlanResponse toPlanResponse(MembershipPlan plan) {
        return new PlanResponse(
                plan.getId(), plan.getName(), plan.getIncludedHoursPerMonth(),
                plan.getOverageDiscount(), plan.getMaxActiveBookings());
    }

    private RoomResponse toRoomResponse(Room room) {
        List<EquipmentResponse> equipment = room.getEquipments().stream()
                .map(this::toEquipmentResponse)
                .toList();
        return new RoomResponse(
                room.getId(), room.getName(), room.getType(), room.getCapacity(), room.getHourlyRate(),
                room.getActive(), room.getLocation().getId(), room.getLocation().getName(), equipment);
    }
}
