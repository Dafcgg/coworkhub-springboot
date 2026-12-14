package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Booking;
import com.coworkhub.persistence.entity.enums.BookingStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Override
    @EntityGraph(attributePaths = {"room", "room.location", "member", "member.plan", "items", "items.service"})
    Optional<Booking> findById(Long id);

    @EntityGraph(attributePaths = {"room", "room.location", "member", "member.plan", "items", "items.service"})
    @Query("""
            SELECT DISTINCT b FROM Booking b
            WHERE (:memberId IS NULL OR b.member.id = :memberId)
              AND (:roomId IS NULL OR b.room.id = :roomId)
              AND (:status IS NULL OR b.status = :status)
              AND (:dayStart IS NULL OR (b.startTime >= :dayStart AND b.startTime < :dayEnd))
            ORDER BY b.startTime ASC
            """)
    List<Booking> findByFilters(
            @Param("memberId") Long memberId,
            @Param("roomId") Long roomId,
            @Param("status") BookingStatus status,
            @Param("dayStart") LocalDateTime dayStart,
            @Param("dayEnd") LocalDateTime dayEnd);

    /**
     * Verifica cruce de horarios (RN-01): extremo con extremo NO se cruza.
     */
    @Query("""
            SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END
            FROM Booking b
            WHERE b.room.id = :roomId
              AND b.status IN :statuses
              AND b.startTime < :endTime
              AND b.endTime > :startTime
            """)
    boolean existsOverlappingBooking(
            @Param("roomId") Long roomId,
            @Param("statuses") Collection<BookingStatus> statuses,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    @Query("""
            SELECT DISTINCT b.room.id
            FROM Booking b
            WHERE b.room.location.id = :locationId
              AND b.status IN :statuses
              AND b.startTime < :endTime
              AND b.endTime > :startTime
            """)
    List<Long> findOccupiedRoomIds(
            @Param("locationId") Long locationId,
            @Param("statuses") Collection<BookingStatus> statuses,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    long countByMemberIdAndStatusInAndStartTimeAfter(
            Long memberId,
            Collection<BookingStatus> statuses,
            LocalDateTime after);

    List<Booking> findByMemberIdAndStartTimeGreaterThanEqualAndStartTimeLessThanAndStatusIn(
            Long memberId,
            LocalDateTime monthStart,
            LocalDateTime nextMonthStart,
            Collection<BookingStatus> statuses);

    @Query("""
            SELECT b FROM Booking b
            WHERE b.member.id = :memberId
              AND b.startTime >= :monthStart
              AND b.startTime < :nextMonthStart
              AND (b.status IN :activeStatuses OR (b.status = :cancelledStatus AND b.cancellationFee > 0))
            ORDER BY b.startTime ASC, b.id ASC
            """)
    List<Booking> findMonthlyUsageBookings(
            @Param("memberId") Long memberId,
            @Param("monthStart") LocalDateTime monthStart,
            @Param("nextMonthStart") LocalDateTime nextMonthStart,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses,
            @Param("cancelledStatus") BookingStatus cancelledStatus);

    boolean existsByRoomId(Long roomId);

    boolean existsByMemberId(Long memberId);
}
