package com.voting.system.controller;

import com.voting.system.dto.admin.AdminDtos.AdminDashboardResponse;
import com.voting.system.dto.admin.AdminDtos.AssignContestantsRequest;
import com.voting.system.dto.admin.AdminDtos.AuditLogResponse;
import com.voting.system.dto.admin.AdminDtos.ContestantRequest;
import com.voting.system.dto.admin.AdminDtos.ContestantResponse;
import com.voting.system.dto.admin.AdminDtos.PollDetailResponse;
import com.voting.system.dto.admin.AdminDtos.PollParticipationResponse;
import com.voting.system.dto.admin.AdminDtos.PollRequest;
import com.voting.system.dto.admin.AdminDtos.PollResponse;
import com.voting.system.dto.admin.AdminDtos.VoterStatusUpdateRequest;
import com.voting.system.dto.admin.AdminDtos.VoterSummaryResponse;
import com.voting.system.dto.results.ResultDtos.PollResultsResponse;
import com.voting.system.entity.PollStatus;
import com.voting.system.service.AdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> dashboard() {
        return ResponseEntity.ok(adminService.getDashboard());
    }

    @GetMapping("/voters")
    public ResponseEntity<List<VoterSummaryResponse>> listVoters(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) Boolean active
    ) {
        return ResponseEntity.ok(adminService.listVoters(search, active));
    }

    @PatchMapping("/voters/{id}/status")
    public ResponseEntity<VoterSummaryResponse> updateVoterStatus(
        @PathVariable UUID id,
        @Valid @RequestBody VoterStatusUpdateRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminService.updateVoterStatus(id, request, httpRequest));
    }

    @PostMapping("/polls")
    public ResponseEntity<PollResponse> createPoll(
        @Valid @RequestBody PollRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createPoll(request, httpRequest));
    }

    @GetMapping("/polls")
    public ResponseEntity<List<PollResponse>> listPolls(@RequestParam(required = false) PollStatus status) {
        return ResponseEntity.ok(adminService.listPolls(status));
    }

    @GetMapping("/polls/{id}")
    public ResponseEntity<PollDetailResponse> getPoll(@PathVariable UUID id) {
        return ResponseEntity.ok(adminService.getPollDetail(id));
    }

    @PutMapping("/polls/{id}")
    public ResponseEntity<PollResponse> updatePoll(
        @PathVariable UUID id,
        @Valid @RequestBody PollRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminService.updatePoll(id, request, httpRequest));
    }

    @PatchMapping("/polls/{id}/schedule")
    public ResponseEntity<PollResponse> schedulePoll(@PathVariable UUID id, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(adminService.schedulePoll(id, httpRequest));
    }

    @PatchMapping("/polls/{id}/open")
    public ResponseEntity<PollResponse> openPoll(@PathVariable UUID id, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(adminService.openPoll(id, httpRequest));
    }

    @PatchMapping("/polls/{id}/close")
    public ResponseEntity<PollResponse> closePoll(@PathVariable UUID id, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(adminService.closePoll(id, httpRequest));
    }

    @PatchMapping("/polls/{id}/archive")
    public ResponseEntity<PollResponse> archivePoll(@PathVariable UUID id, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(adminService.archivePoll(id, httpRequest));
    }

    @PostMapping("/contestants")
    public ResponseEntity<ContestantResponse> createContestant(
        @Valid @RequestBody ContestantRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createContestant(request, httpRequest));
    }

    @GetMapping("/contestants")
    public ResponseEntity<List<ContestantResponse>> listContestants(@RequestParam(required = false) String search) {
        return ResponseEntity.ok(adminService.listContestants(search));
    }

    @PutMapping("/contestants/{id}")
    public ResponseEntity<ContestantResponse> updateContestant(
        @PathVariable UUID id,
        @Valid @RequestBody ContestantRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminService.updateContestant(id, request, httpRequest));
    }

    @DeleteMapping("/contestants/{id}")
    public ResponseEntity<Void> deleteContestant(@PathVariable UUID id, HttpServletRequest httpRequest) {
        adminService.deleteContestant(id, httpRequest);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/polls/{id}/contestants")
    public ResponseEntity<List<ContestantResponse>> assignContestants(
        @PathVariable UUID id,
        @Valid @RequestBody AssignContestantsRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminService.assignContestantsToPoll(id, request, httpRequest));
    }

    @DeleteMapping("/polls/{id}/contestants/{contestantId}")
    public ResponseEntity<Void> removeContestantFromPoll(
        @PathVariable UUID id,
        @PathVariable UUID contestantId,
        HttpServletRequest httpRequest
    ) {
        adminService.removeContestantFromPoll(id, contestantId, httpRequest);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/polls/{id}/results")
    public ResponseEntity<PollResultsResponse> getPollResults(@PathVariable UUID id) {
        return ResponseEntity.ok(adminService.getPollResults(id));
    }

    @GetMapping("/polls/{id}/results/export")
    public ResponseEntity<byte[]> exportPollResults(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "csv") String format,
        HttpServletRequest httpRequest
    ) {
        byte[] bytes = adminService.exportPollResults(id, format, httpRequest);
        boolean isPdf = "pdf".equalsIgnoreCase(format);
        MediaType mediaType = isPdf ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("text/csv");
        String filename = "poll-" + id + "-results." + (isPdf ? "pdf" : "csv");

        return ResponseEntity.ok()
            .contentType(mediaType)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .body(bytes);
    }

    @GetMapping("/polls/{id}/participation")
    public ResponseEntity<PollParticipationResponse> getPollParticipation(@PathVariable UUID id) {
        return ResponseEntity.ok(adminService.getPollParticipation(id));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<Page<AuditLogResponse>> getAuditLogs(
        @RequestParam(required = false) String action,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminService.getAuditLogs(action, page, size));
    }
}
