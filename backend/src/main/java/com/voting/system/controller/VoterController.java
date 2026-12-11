package com.voting.system.controller;

import com.voting.system.dto.admin.AdminDtos.ContestantResponse;
import com.voting.system.dto.auth.UserProfileResponse;
import com.voting.system.dto.results.ResultDtos.PollResultsResponse;
import com.voting.system.dto.voter.VoterDtos.CastVoteRequest;
import com.voting.system.dto.voter.VoterDtos.VoteConfirmationResponse;
import com.voting.system.dto.voter.VoterDtos.VoterDashboardResponse;
import com.voting.system.dto.voter.VoterDtos.VoterPollDetailResponse;
import com.voting.system.dto.voter.VoterDtos.VoterPollSummaryResponse;
import com.voting.system.dto.voter.VoterDtos.VoterProfileUpdateRequest;
import com.voting.system.dto.voter.VoterDtos.VotingHistoryItemResponse;
import com.voting.system.entity.PollStatus;
import com.voting.system.service.VoterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/voter")
@PreAuthorize("hasRole('VOTER')")
public class VoterController {

    private final VoterService voterService;

    public VoterController(VoterService voterService) {
        this.voterService = voterService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<VoterDashboardResponse> dashboard() {
        return ResponseEntity.ok(voterService.getDashboard());
    }

    @PatchMapping("/profile")
    public ResponseEntity<UserProfileResponse> updateProfile(
        @Valid @RequestBody VoterProfileUpdateRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(voterService.updateProfile(request, httpRequest));
    }

    @GetMapping("/polls")
    public ResponseEntity<List<VoterPollSummaryResponse>> listPolls(@RequestParam(required = false) PollStatus status) {
        return ResponseEntity.ok(voterService.listPolls(status));
    }

    @GetMapping("/polls/{id}")
    public ResponseEntity<VoterPollDetailResponse> getPollDetail(@PathVariable UUID id) {
        return ResponseEntity.ok(voterService.getPollDetail(id));
    }

    @GetMapping("/polls/{id}/contestants")
    public ResponseEntity<List<ContestantResponse>> getPollContestants(@PathVariable UUID id) {
        return ResponseEntity.ok(voterService.getPollContestants(id));
    }

    @PostMapping("/polls/{id}/vote")
    public ResponseEntity<VoteConfirmationResponse> castVote(
        @PathVariable UUID id,
        @Valid @RequestBody CastVoteRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(voterService.castVote(id, request, httpRequest));
    }

    @GetMapping("/voting-history")
    public ResponseEntity<List<VotingHistoryItemResponse>> votingHistory() {
        return ResponseEntity.ok(voterService.getVotingHistory());
    }

    @GetMapping("/polls/{id}/results")
    public ResponseEntity<PollResultsResponse> getClosedPollResults(@PathVariable UUID id) {
        return ResponseEntity.ok(voterService.getClosedPollResults(id));
    }
}
