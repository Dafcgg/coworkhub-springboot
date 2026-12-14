package com.coworkhub.presentation.dto;

import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.persistence.entity.enums.MemberStatus;
import com.coworkhub.persistence.entity.enums.Role;
import com.coworkhub.persistence.entity.enums.RoomType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

public final class ApiDtos {

    private ApiDtos() {
    }

    public record LocationRequest(
            @NotBlank String name,
            @NotBlank String city,
            @NotBlank String address,
            @NotNull LocalTime openingTime,
            @NotNull LocalTime closingTime) {
    }

    public record LocationResponse(
            Long id, String name, String city, String address, LocalTime openingTime, LocalTime closingTime) {
    }

    public record EquipmentRequest(@NotBlank String name) {
    }

    public record EquipmentResponse(Long id, String name) {
    }

    public record ServiceRequest(
            @NotBlank String name,
            @NotNull @PositiveOrZero BigDecimal unitPrice) {
    }

    public record ServiceResponse(Long id, String name, BigDecimal unitPrice) {
    }

    public record PlanRequest(
            @NotBlank String name,
            @NotNull @PositiveOrZero Integer includedHoursPerMonth,
            @NotNull @PositiveOrZero @jakarta.validation.constraints.DecimalMax("100.00")
                    BigDecimal overageDiscount,
            @NotNull @Positive Integer maxActiveBookings) {
    }

    public record PlanResponse(
            Long id, String name, Integer includedHoursPerMonth, BigDecimal overageDiscount, Integer maxActiveBookings) {
    }

    public record RoomRequest(
            @NotBlank String name,
            @NotNull RoomType type,
            @NotNull @Positive Integer capacity,
            @NotNull @PositiveOrZero BigDecimal hourlyRate,
            @NotNull Boolean active,
            @NotNull @Positive Long locationId,
            List<@Positive Long> equipmentIds) {
    }

    public record RoomResponse(
            Long id,
            String name,
            RoomType type,
            Integer capacity,
            BigDecimal hourlyRate,
            Boolean active,
            Long locationId,
            String locationName,
            List<EquipmentResponse> equipments) {
    }

    public record MemberCreateRequest(
            @NotBlank @Size(max = 40) String documentNumber,
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 150) String email,
            @NotNull @Positive Long planId,
            @NotBlank @Size(max = 80) String username,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record MemberUpdateRequest(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 150) String email,
            @NotNull @Positive Long planId) {
    }

    public record MemberResponse(
            Long id,
            String documentNumber,
            String fullName,
            String email,
            MemberStatus status,
            Long planId,
            String planName,
            String username) {
    }

    public record ConsumptionResponse(
            YearMonth month,
            BigDecimal includedHours,
            BigDecimal usedHours,
            BigDecimal remainingHours,
            BigDecimal overageHours) {
    }

    public record ServiceSelection(
            @NotNull @Positive Long serviceId,
            @NotNull @Positive Integer quantity) {
    }

    public record BookingCreateRequest(
            @NotNull @Positive Long memberId,
            @NotNull @Positive Long roomId,
            @NotNull LocalDateTime startTime,
            @NotNull LocalDateTime endTime,
            @NotNull @Positive Integer attendees,
            List<@Valid ServiceSelection> services) {
    }

    public record BookingServiceRequest(
            @NotNull @Positive Long serviceId,
            @NotNull @Positive Integer quantity) {
    }

    public record BookingItemResponse(Long serviceId, String serviceName, Integer quantity, BigDecimal appliedUnitPrice) {
    }

    public record BookingResponse(
            Long id,
            LocalDateTime startTime,
            LocalDateTime endTime,
            Integer attendees,
            BookingStatus status,
            BigDecimal roomCost,
            BigDecimal servicesCost,
            BigDecimal totalCost,
            BigDecimal cancellationFee,
            Long roomId,
            String roomName,
            Long memberId,
            String memberName,
            List<BookingItemResponse> services) {
    }

    public record CancellationResponse(Long bookingId, BookingStatus status, BigDecimal cancellationFee) {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record TokenResponse(String token, String tokenType, long expiresInSeconds) {
    }

    public record ProfileResponse(String username, Role role, Long miembroId) {
    }
}
