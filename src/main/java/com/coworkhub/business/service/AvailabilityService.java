package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.ApiDtos.RoomResponse;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface AvailabilityService {

    List<RoomResponse> findAvailable(
            Long locationId, LocalDate date, LocalTime from, LocalTime to, Integer minCapacity, List<Long> equipmentIds);
}
