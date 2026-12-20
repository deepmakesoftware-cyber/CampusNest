package com.campusnest.agreement;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.agreement.AgreementDtos.AgreementSummary;
import com.campusnest.agreement.AgreementDtos.AgreementView;
import com.campusnest.agreement.AgreementDtos.ClauseBody;
import com.campusnest.agreement.AgreementDtos.CreateBody;
import com.campusnest.agreement.AgreementDtos.RevisionBody;
import com.campusnest.agreement.AgreementDtos.SignBody;
import com.campusnest.agreement.AgreementDtos.TitleBody;
import com.campusnest.auth.AppUserPrincipal;

import jakarta.validation.Valid;

/** B18 roommate agreements. STUDENT area only (/api/v1/student/**). */
@RestController
@RequestMapping("/api/v1/student/agreements")
public class AgreementController {

    private final AgreementService service;

    public AgreementController(AgreementService service) {
        this.service = service;
    }

    @GetMapping
    public List<AgreementSummary> mine(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.mine(me.getId());
    }

    /** 201 with a new agreement, or 200 with the one that already exists for this pair or household. */
    @PostMapping
    public ResponseEntity<AgreementView> create(@AuthenticationPrincipal AppUserPrincipal me, @RequestBody CreateBody body) {
        AgreementService.Created c = service.create(me.getId(), body);
        return ResponseEntity.status(c.created() ? HttpStatus.CREATED : HttpStatus.OK).body(c.agreement());
    }

    @GetMapping("/{id}")
    public AgreementView get(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id) {
        return service.get(me.getId(), id);
    }

    @PutMapping("/{id}/title")
    public AgreementView rename(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id, @Valid @RequestBody TitleBody body) {
        return service.rename(me.getId(), id, body.revision(), body.title());
    }

    @PostMapping("/{id}/clauses")
    @ResponseStatus(HttpStatus.CREATED)
    public AgreementView addClause(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id, @Valid @RequestBody ClauseBody body) {
        return service.addClause(me.getId(), id, body);
    }

    @PutMapping("/{id}/clauses/{clauseId}")
    public AgreementView updateClause(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id,
            @PathVariable Long clauseId, @Valid @RequestBody ClauseBody body) {
        return service.updateClause(me.getId(), id, clauseId, body);
    }

    @DeleteMapping("/{id}/clauses/{clauseId}")
    public AgreementView deleteClause(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id,
            @PathVariable Long clauseId, @RequestParam int revision) {
        return service.deleteClause(me.getId(), id, clauseId, revision);
    }

    @PostMapping("/{id}/rebuild")
    public AgreementView rebuild(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id, @Valid @RequestBody RevisionBody body) {
        return service.rebuild(me.getId(), id, body.revision());
    }

    /** B19: typed name + consent + the SHA-256 of the text shown. */
    @PostMapping("/{id}/sign")
    public AgreementView sign(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id, @Valid @RequestBody SignBody body) {
        return service.sign(me.getId(), id, body);
    }

    @PostMapping("/{id}/withdraw-signature")
    public AgreementView withdrawSignature(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id) {
        return service.withdrawSignature(me.getId(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id, @RequestParam int revision) {
        service.delete(me.getId(), id, revision);
    }
}
