package com.coworkhub.business.service;

import com.coworkhub.persistence.entity.enums.MemberStatus;
import com.coworkhub.presentation.dto.ApiDtos.ConsumptionResponse;
import com.coworkhub.presentation.dto.ApiDtos.MemberCreateRequest;
import com.coworkhub.presentation.dto.ApiDtos.MemberResponse;
import com.coworkhub.presentation.dto.ApiDtos.MemberUpdateRequest;
import java.time.YearMonth;
import java.util.List;

public interface MemberService {

    List<MemberResponse> findMembers(String name, MemberStatus status);
    MemberResponse findMember(Long id);
    MemberResponse createMember(MemberCreateRequest request);
    MemberResponse updateMember(Long id, MemberUpdateRequest request);
    MemberResponse changeStatus(Long id, MemberStatus status);
    void deleteMember(Long id);
    ConsumptionResponse consumption(Long id, YearMonth month);
}
