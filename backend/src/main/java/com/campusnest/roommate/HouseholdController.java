package com.campusnest.roommate;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/student/roommates")
public class HouseholdController {
    private final GroupService groups;
    private final AgreementService agreements;

    public HouseholdController(GroupService groups, AgreementService agreements) {
        this.groups = groups;
        this.agreements = agreements;
    }

    public record CreateGroup(@NotBlank @Size(max = 60) String name,
            @NotNull @Size(min = 1, max = 10) List<@NotNull Long> members) {}
    public record Sign(@NotBlank @Size(max = 60) String signature, @NotBlank @Size(max = 5000) String clauses) {}

    @GetMapping("/groups")
    public List<GroupService.GroupView> groups(@AuthenticationPrincipal AppUserPrincipal me) {
        return groups.groups(me.getId());
    }

    @PostMapping("/groups")
    public long create(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody CreateGroup body) {
        return groups.create(me.getId(), body.name(), body.members());
    }

    @PostMapping("/groups/{id}/{action}")
    public void act(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable long id, @PathVariable String action,
            @RequestParam(required = false) Long application) {
        groups.act(id, me.getId(), action, application);
    }

    @GetMapping("/agreements/{kind}/{id}")
    public AgreementService.Document agreement(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String kind,
            @PathVariable long id) {
        return agreements.view(kind, id, me.getId());
    }

    public record RuleChange(@NotBlank String key, @NotNull Boolean include, @NotBlank @Size(max = 5000) String clauses) {}

    @PostMapping("/agreements/{kind}/{id}/rules")
    public AgreementService.Document revise(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String kind,
            @PathVariable long id, @Valid @RequestBody RuleChange change) {
        return agreements.revise(kind, id, me.getId(), change);
    }

    @PostMapping("/agreements/{kind}/{id}")
    public AgreementService.Document sign(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable String kind,
            @PathVariable long id, @Valid @RequestBody Sign body) {
        return agreements.sign(kind, id, me.getId(), body.signature(), body.clauses());
    }
}
