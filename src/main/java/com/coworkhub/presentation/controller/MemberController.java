package com.coworkhub.presentation.controller;

import com.coworkhub.business.service.MemberService;
import com.coworkhub.persistence.entity.enums.MemberStatus;
import com.coworkhub.presentation.dto.ApiDtos.ConsumptionResponse;
import com.coworkhub.presentation.dto.ApiDtos.MemberCreateRequest;
import com.coworkhub.presentation.dto.ApiDtos.MemberResponse;
import com.coworkhub.presentation.dto.ApiDtos.MemberUpdateRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.YearMonth;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/miembros")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Members", description = "Registro, estado y consumo mensual de miembros")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public List<MemberResponse> members(
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) MemberStatus estado) {
        return memberService.findMembers(nombre, estado);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.canAccessMemberOrMissing(authentication, #p0))")
    public MemberResponse member(@PathVariable Long id) {
        return memberService.findMember(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public ResponseEntity<MemberResponse> create(@Valid @RequestBody MemberCreateRequest request) {
        MemberResponse response = memberService.createMember(request);
        return ResponseEntity.created(URI.create("/api/miembros/" + response.id())).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public MemberResponse update(@PathVariable Long id, @Valid @RequestBody MemberUpdateRequest request) {
        return memberService.updateMember(id, request);
    }

    @PatchMapping("/{id}/suspender")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public MemberResponse suspend(@PathVariable Long id) {
        return memberService.changeStatus(id, MemberStatus.SUSPENDED);
    }

    @PatchMapping("/{id}/activar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public MemberResponse activate(@PathVariable Long id) {
        return memberService.changeStatus(id, MemberStatus.ACTIVE);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        memberService.deleteMember(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/consumo")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or "
            + "(hasRole('MEMBER') and @resourceAuthorization.canAccessMemberOrMissing(authentication, #p0))")
    public ConsumptionResponse consumption(
            @PathVariable Long id,
            @RequestParam(required = false) YearMonth mes) {
        return memberService.consumption(id, mes);
    }
}
