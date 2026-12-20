package com.campusnest.roommate;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.roommate.HouseholdDtos.HouseholdMatch;
import com.campusnest.roommate.HouseholdDtos.HouseholdRequestBody;
import com.campusnest.roommate.HouseholdDtos.HouseholdView;
import com.campusnest.roommate.HouseholdDtos.InviteBody;
import com.campusnest.roommate.HouseholdDtos.InviteForMe;
import com.campusnest.roommate.HouseholdDtos.JoinBody;
import com.campusnest.roommate.HouseholdDtos.MyJoinRequest;
import com.campusnest.roommate.HouseholdDtos.VoteBody;

import jakarta.validation.Valid;

/** B17 households and group matching. STUDENT area only (/api/v1/student/**). */
@RestController
@RequestMapping("/api/v1/student/households")
public class HouseholdController {

    private final HouseholdService service;

    public HouseholdController(HouseholdService service) {
        this.service = service;
    }

    /** 204 if the student is not in a household. */
    @GetMapping("/mine")
    public ResponseEntity<HouseholdView> mine(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.mine(me.getId()).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HouseholdView create(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody HouseholdRequestBody body) {
        return service.create(me.getId(), body);
    }

    @PutMapping("/mine")
    public HouseholdView update(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody HouseholdRequestBody body) {
        return service.update(me.getId(), body);
    }

    @PostMapping("/mine/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@AuthenticationPrincipal AppUserPrincipal me) {
        service.leave(me.getId());
    }

    @PostMapping("/mine/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public HouseholdView invite(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody InviteBody body) {
        return service.invite(me.getId(), body.studentId(), body.message());
    }

    /** Invitations waiting for this student. */
    @GetMapping("/invites")
    public List<InviteForMe> invites(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.invitesForMe(me.getId());
    }

    /** action = accept | decline (the invitee) or withdraw (a member). */
    @PostMapping("/invites/{id}/{action}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void answerInvite(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id, @PathVariable String action) {
        service.answerInvite(me.getId(), id, action);
    }

    /** Households with an open spot where the student fits every member. */
    @GetMapping("/matches")
    public List<HouseholdMatch> matches(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.matches(me.getId());
    }

    @PostMapping("/{id}/join")
    @ResponseStatus(HttpStatus.CREATED)
    public MyJoinRequest join(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id,
            @Valid @RequestBody JoinBody body) {
        return service.askToJoin(me.getId(), id, body.message());
    }

    @GetMapping("/my-requests")
    public List<MyJoinRequest> myRequests(@AuthenticationPrincipal AppUserPrincipal me) {
        return service.myJoinRequests(me.getId());
    }

    @PostMapping("/my-requests/{id}/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id) {
        service.withdrawJoin(me.getId(), id);
    }

    /** A member's vote on a request to join their household. */
    @PostMapping("/mine/requests/{id}/vote")
    public HouseholdView vote(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long id,
            @Valid @RequestBody VoteBody body) {
        return service.vote(me.getId(), id, body.approve());
    }
}
