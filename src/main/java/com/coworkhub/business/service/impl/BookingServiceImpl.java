package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.ForbiddenOperationException;
import com.coworkhub.business.exception.InvalidRequestException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.exception.RuleViolationException;
import com.coworkhub.business.service.BookingService;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.BookingItem;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.persistence.entity.enums.MemberStatus;
import com.coworkhub.persistence.entity.enums.Role;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.presentation.dto.ApiDtos.BookingCreateRequest;
import com.coworkhub.presentation.dto.ApiDtos.BookingItemResponse;
import com.coworkhub.presentation.dto.ApiDtos.BookingResponse;
import com.coworkhub.presentation.dto.ApiDtos.BookingServiceRequest;
import com.coworkhub.presentation.dto.ApiDtos.CancellationResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookingServiceImpl implements BookingService {

    private static final Set<BookingStatus> ACTIVE_STATUSES =
            Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);
    private static final Set<BookingStatus> USAGE_STATUSES =
            Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED);
    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final BookingRepository bookingRepository;
    private final RoomRepository roomRepository;
    private final MemberRepository memberRepository;
    private final AdditionalServiceRepository serviceRepository;
    private final UserAccountRepository userAccountRepository;
    private final Clock clock;

    public BookingServiceImpl(
            BookingRepository bookingRepository,
            RoomRepository roomRepository,
            MemberRepository memberRepository,
            AdditionalServiceRepository serviceRepository,
            UserAccountRepository userAccountRepository,
            Clock clock) {
        this.bookingRepository = bookingRepository;
        this.roomRepository = roomRepository;
        this.memberRepository = memberRepository;
        this.serviceRepository = serviceRepository;
        this.userAccountRepository = userAccountRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public BookingResponse create(BookingCreateRequest request) {
        Room room = roomRepository.findByIdForUpdate(request.roomId())
                .orElseThrow(() -> new ResourceNotFoundException("Sala no encontrada"));
        Member member = memberRepository.findById(request.memberId())
                .orElseThrow(() -> new ResourceNotFoundException("Miembro no encontrado"));
        assertCanBookFor(member);
        validateBooking(request, room, member);
        if (bookingRepository.existsOverlappingBooking(
                room.getId(), ACTIVE_STATUSES, request.startTime(), request.endTime())) {
            throw new RuleViolationException("RN-01", "La sala ya está reservada en ese horario");
        }

        Booking booking = new Booking();
        booking.setStartTime(request.startTime());
        booking.setEndTime(request.endTime());
        booking.setAttendees(request.attendees());
        booking.setRoom(room);
        booking.setMember(member);
        if (request.services() != null) {
            for (var selection : request.services()) {
                addItem(booking, selection.serviceId(), selection.quantity());
            }
        }
        updateServicesCost(booking);
        booking.setTotalCost(booking.getServicesCost());
        booking = bookingRepository.saveAndFlush(booking);
        repriceMonthlyBookings(member, request.startTime());
        return toResponse(findBooking(booking.getId()));
    }

    @Override
    public BookingResponse find(Long id) {
        Booking booking = findBooking(id);
        assertCanView(booking);
        return toResponse(booking);
    }

    @Override
    public List<BookingResponse> findBookings(
            Long memberId, Long roomId, LocalDate date, BookingStatus status) {
        if ((roomId == null) != (date == null)) {
            throw new InvalidRequestException("VALIDATION", "Para filtrar por sala debes indicar también la fecha");
        }
        if (isMemberAccount()) {
            Member currentMember = currentMember();
            if (memberId == null || !currentMember.getId().equals(memberId)) {
                throw new ForbiddenOperationException("Un miembro solo puede listar sus propias reservas");
            }
        }
        LocalDateTime from = date == null ? null : date.atStartOfDay();
        LocalDateTime until = date == null ? null : date.plusDays(1).atStartOfDay();
        return bookingRepository.findByFilters(memberId, roomId, status, from, until)
                .stream()
                .filter(booking -> !isMemberAccount() || booking.getMember().getId().equals(memberId))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public BookingResponse addService(Long id, BookingServiceRequest request) {
        Booking booking = findBooking(id);
        assertCanView(booking);
        requirePending(booking);
        addItem(booking, request.serviceId(), request.quantity());
        updateServicesCost(booking);
        return toResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public BookingResponse removeService(Long id, Long serviceId) {
        Booking booking = findBooking(id);
        assertCanView(booking);
        requirePending(booking);
        BookingItem item = booking.getItems().stream()
                .filter(existing -> existing.getService().getId().equals(serviceId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("El servicio no está asociado a la reserva"));
        booking.removeItem(item);
        updateServicesCost(booking);
        return toResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public BookingResponse confirm(Long id) {
        Booking booking = findBooking(id);
        requireStatus(booking, BookingStatus.PENDING);
        booking.setStatus(BookingStatus.CONFIRMED);
        return toResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public CancellationResponse cancel(Long id) {
        Booking booking = findBooking(id);
        assertCanView(booking);
        if (!ACTIVE_STATUSES.contains(booking.getStatus())) {
            throw new RuleViolationException("RN-09", "Solo se pueden cancelar reservas pendientes o confirmadas");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Duration remaining = Duration.between(now, booking.getStartTime());
        if (remaining.compareTo(Duration.ofHours(2)) < 0) {
            throw new RuleViolationException("RN-08", "No se puede cancelar con menos de 2 horas de anticipación");
        }
        BigDecimal fee = remaining.compareTo(Duration.ofHours(24)) >= 0
                ? BigDecimal.ZERO
                : booking.getRoomCost().multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancellationFee(fee);
        booking.setTotalCost(fee);
        bookingRepository.saveAndFlush(booking);
        repriceMonthlyBookings(booking.getMember(), booking.getStartTime());
        return new CancellationResponse(booking.getId(), booking.getStatus(), fee);
    }

    @Override
    @Transactional
    public BookingResponse complete(Long id) {
        Booking booking = findBooking(id);
        requireStatus(booking, BookingStatus.CONFIRMED);
        if (booking.getEndTime().isAfter(LocalDateTime.now(clock))) {
            throw new RuleViolationException("RN-09", "La reserva no puede completarse antes de su hora de finalización");
        }
        booking.setStatus(BookingStatus.COMPLETED);
        return toResponse(bookingRepository.save(booking));
    }

    private void validateBooking(BookingCreateRequest request, Room room, Member member) {
        if (member.getStatus() != MemberStatus.ACTIVE) {
            throw new RuleViolationException("RN-05", "El miembro está suspendido y no puede reservar");
        }
        if (!Boolean.TRUE.equals(room.getActive())) {
            throw new RuleViolationException("RN-04", "La sala no está activa");
        }
        if (request.attendees() > room.getCapacity()) {
            throw new RuleViolationException("RN-04", "La cantidad de asistentes supera la capacidad de la sala");
        }
        LocalDateTime start = request.startTime();
        LocalDateTime end = request.endTime();
        long seconds = Duration.between(start, end).toSeconds();
        if (!start.toLocalDate().equals(end.toLocalDate())
                || seconds < 30 * 60L
                || seconds > 8 * 60 * 60L
                || seconds % (30 * 60L) != 0) {
            throw new RuleViolationException("RN-02", "La reserva debe durar de 30 minutos a 8 horas en múltiplos de 30");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!start.isAfter(now) || start.isBefore(now.plusHours(1))) {
            throw new RuleViolationException("RN-03", "La reserva debe ser futura y hacerse con al menos 1 hora de anticipación");
        }
        LocalTime opening = room.getLocation().getOpeningTime();
        LocalTime closing = room.getLocation().getClosingTime();
        if (start.toLocalTime().isBefore(opening) || end.toLocalTime().isAfter(closing)) {
            throw new RuleViolationException("RN-03", "La reserva debe estar dentro del horario de la sede");
        }
        long activeFutureBookings = bookingRepository.countByMemberIdAndStatusInAndStartTimeAfter(
                member.getId(), ACTIVE_STATUSES, now);
        if (activeFutureBookings >= member.getPlan().getMaxActiveBookings()) {
            throw new RuleViolationException("RN-06", "El miembro alcanzó el máximo de reservas activas de su plan");
        }
    }

    private void addItem(Booking booking, Long serviceId, Integer quantity) {
        AdditionalService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Servicio adicional no encontrado"));
        BookingItem existing = booking.getItems().stream()
                .filter(item -> item.getService().getId().equals(serviceId))
                .findFirst()
                .orElse(null);
        if (existing == null) {
            booking.addItem(new BookingItem(quantity, service.getUnitPrice(), service));
        } else {
            existing.setQuantity(Math.addExact(existing.getQuantity(), quantity));
        }
    }

    private void updateServicesCost(Booking booking) {
        BigDecimal servicesCost = booking.getItems().stream()
                .map(item -> item.getAppliedUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        booking.setServicesCost(servicesCost);
        booking.setTotalCost(booking.getRoomCost().add(servicesCost));
    }

    private void repriceMonthlyBookings(Member member, LocalDateTime reference) {
        YearMonth month = YearMonth.from(reference);
        List<Booking> bookings = bookingRepository.findMonthlyUsageBookings(
                member.getId(),
                month.atDay(1).atStartOfDay(),
                month.plusMonths(1).atDay(1).atStartOfDay(),
                USAGE_STATUSES,
                BookingStatus.CANCELLED);
        BigDecimal usedHours = BigDecimal.ZERO;
        BigDecimal includedHours = BigDecimal.valueOf(member.getPlan().getIncludedHoursPerMonth());
        BigDecimal discount = member.getPlan().getOverageDiscount().divide(ONE_HUNDRED, 4, RoundingMode.HALF_UP);
        for (Booking booking : bookings) {
            BigDecimal duration = durationHours(booking);
            BigDecimal usedAfter = usedHours.add(duration);
            BigDecimal overage = usedAfter.subtract(includedHours).max(BigDecimal.ZERO)
                    .subtract(usedHours.subtract(includedHours).max(BigDecimal.ZERO));
            if (booking.getStatus() != BookingStatus.CANCELLED) {
                BigDecimal roomCost = overage
                        .multiply(booking.getRoom().getHourlyRate())
                        .multiply(BigDecimal.ONE.subtract(discount))
                        .setScale(2, RoundingMode.HALF_UP);
                booking.setRoomCost(roomCost);
                booking.setTotalCost(roomCost.add(booking.getServicesCost()));
            }
            usedHours = usedAfter;
        }
        bookingRepository.saveAll(bookings);
    }

    private BigDecimal durationHours(Booking booking) {
        return BigDecimal.valueOf(Duration.between(booking.getStartTime(), booking.getEndTime()).toMinutes())
                .divide(SIXTY, 2, RoundingMode.HALF_UP);
    }

    private void requirePending(Booking booking) {
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new RuleViolationException("RN-10", "Los servicios solo se pueden cambiar en reservas pendientes");
        }
    }

    private void requireStatus(Booking booking, BookingStatus expected) {
        if (booking.getStatus() != expected) {
            throw new RuleViolationException("RN-09", "La transición de estado solicitada no está permitida");
        }
    }

    private Booking findBooking(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reserva no encontrada"));
    }

    private void assertCanBookFor(Member member) {
        if (!isMemberAccount()) {
            return;
        }
        if (!currentMember().getId().equals(member.getId())) {
            throw new ForbiddenOperationException("Un miembro solo puede reservar a su propio nombre");
        }
    }

    private void assertCanView(Booking booking) {
        if (isMemberAccount() && !currentMember().getId().equals(booking.getMember().getId())) {
            throw new ForbiddenOperationException("Solo puedes acceder a tus propias reservas");
        }
    }

    private boolean isMemberAccount() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> authority.getAuthority().equals("ROLE_MEMBER"));
    }

    private Member currentMember() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ForbiddenOperationException("Se requiere una cuenta autenticada");
        }
        UserAccount account = userAccountRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ForbiddenOperationException("La cuenta autenticada no existe"));
        if (account.getRole() != Role.MEMBER || account.getMember() == null) {
            throw new ForbiddenOperationException("La cuenta no está vinculada a un miembro");
        }
        return memberRepository.findById(account.getMember().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Miembro no encontrado"));
    }

    private BookingResponse toResponse(Booking booking) {
        List<BookingItemResponse> items = booking.getItems().stream()
                .map(item -> new BookingItemResponse(
                        item.getService().getId(),
                        item.getService().getName(),
                        item.getQuantity(),
                        item.getAppliedUnitPrice()))
                .toList();
        return new BookingResponse(
                booking.getId(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getAttendees(),
                booking.getStatus(),
                booking.getRoomCost(),
                booking.getServicesCost(),
                booking.getTotalCost(),
                booking.getCancellationFee(),
                booking.getRoom().getId(),
                booking.getRoom().getName(),
                booking.getMember().getId(),
                booking.getMember().getFullName(),
                items);
    }
}
