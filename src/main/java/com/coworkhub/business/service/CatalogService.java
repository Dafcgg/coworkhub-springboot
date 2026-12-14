package com.coworkhub.business.service;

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

public interface CatalogService {

    List<LocationResponse> locations();
    LocationResponse location(Long id);
    LocationResponse createLocation(LocationRequest request);
    LocationResponse updateLocation(Long id, LocationRequest request);
    void deleteLocation(Long id);

    List<RoomResponse> rooms(Long locationId);
    RoomResponse room(Long id);
    RoomResponse createRoom(RoomRequest request);
    RoomResponse updateRoom(Long id, RoomRequest request);
    void deleteRoom(Long id);

    List<EquipmentResponse> equipment();
    EquipmentResponse equipment(Long id);
    EquipmentResponse createEquipment(EquipmentRequest request);
    EquipmentResponse updateEquipment(Long id, EquipmentRequest request);
    void deleteEquipment(Long id);

    List<ServiceResponse> services();
    ServiceResponse service(Long id);
    ServiceResponse createService(ServiceRequest request);
    ServiceResponse updateService(Long id, ServiceRequest request);
    void deleteService(Long id);

    List<PlanResponse> plans();
    PlanResponse plan(Long id);
    PlanResponse createPlan(PlanRequest request);
    PlanResponse updatePlan(Long id, PlanRequest request);
    void deletePlan(Long id);
}
