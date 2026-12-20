package com.campusnest.recovery;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.moderation.CleanLanguage;
import com.campusnest.recovery.RecoveryService.Alert;
import com.campusnest.recovery.RecoveryService.Alternatives;
import com.campusnest.recovery.RecoveryService.SendResult;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/student/recovery")
public class RecoveryController {

    private final RecoveryService service;

    public RecoveryController(RecoveryService service) {
        this.service = service;
    }

    @GetMapping("/alerts")
    public List<Alert> alerts(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.alerts(me.getId());
    }

    @PostMapping("/alerts/{listingId}/dismiss")
    public ResponseEntity<Void> dismiss(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long listingId) {
        service.dismiss(me.getId(), listingId);
        return ResponseEntity.noContent().build();
    }

    /** GET /api/v1/student/recovery/alternatives?failedListingId=12 (optional). 409 if preferences/college missing. */
    @GetMapping("/alternatives")
    public Alternatives alternatives(@AuthenticationPrincipal AppUserPrincipal me,
            @RequestParam(required = false) Long failedListingId) {
        return service.alternatives(me.getId(), failedListingId);
    }

    @PostMapping("/messages")
    public List<SendResult> sendUrgent(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody UrgentRequest request) {
        return service.sendUrgent(me.getId(), request.listingIds(), request.message(), Boolean.TRUE.equals(request.shareContact()));
    }

    public record UrgentRequest(
            @NotEmpty @Size(max = RecoveryService.MAX_URGENT_MESSAGES) List<@NotNull Long> listingIds,
            @NotBlank @Size(max = 2000) @CleanLanguage(area = "message") String message,
            Boolean shareContact) {
    }
}
