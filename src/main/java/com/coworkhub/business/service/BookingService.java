package com.coworkhub.business.service;

import com.coworkhub.persistence.entity.enums.BookingStatus;
import com.coworkhub.presentation.dto.ApiDtos.BookingCreateRequest;
import com.coworkhub.presentation.dto.ApiDtos.BookingResponse;
import com.coworkhub.presentation.dto.ApiDtos.BookingServiceRequest;
import com.coworkhub.presentation.dto.ApiDtos.CancellationResponse;
import java.time.LocalDate;
import java.util.List;

public interface BookingService {

    BookingResponse create(BookingCreateRequest request);
    BookingResponse find(Long id);
    List<BookingResponse> findBookings(Long memberId, Long roomId, LocalDate date, BookingStatus status);
    BookingResponse addService(Long id, BookingServiceRequest request);
    BookingResponse removeService(Long id, Long serviceId);
    BookingResponse confirm(Long id);
    CancellationResponse cancel(Long id);
    BookingResponse complete(Long id);
}
