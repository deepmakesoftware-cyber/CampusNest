package com.campusnest.student;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.listing.ListingTypes.GenderPolicy;
import com.campusnest.listing.PublicListingDtos.ListingCard;
import com.campusnest.listing.PublicListingDtos.SuitableFor;
import com.campusnest.listing.PublicListingService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/v1/student/recovery")
public class RecoveryController {
    private final JdbcTemplate db;
    private final StudentProfileRepository profiles;
    private final PublicListingService listings;

    public RecoveryController(JdbcTemplate db, StudentProfileRepository profiles, PublicListingService listings) {
        this.db = db;
        this.profiles = profiles;
        this.listings = listings;
    }

    public enum Stage { SEARCHING, CONTACTED, ARRANGED, MOVED }
    public record Plan(@NotNull LocalDate deadline, @Min(15) @Max(30) int stayDays, @NotNull Stage stage) {}

    @GetMapping
    public ResponseEntity<Plan> plan(@AuthenticationPrincipal AppUserPrincipal me) {
        return db.query("select deadline, stay_days, stage from recovery_plans where user_id=?",
                (rs, i) -> new Plan(rs.getObject(1, LocalDate.class), rs.getInt(2), Stage.valueOf(rs.getString(3))),
                me.getId()).stream().findFirst().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping
    public Plan save(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody Plan plan) {
        db.update("""
                insert into recovery_plans(user_id, deadline, stay_days, stage) values (?,?,?,?)
                on conflict(user_id) do update set deadline=excluded.deadline, stay_days=excluded.stay_days, stage=excluded.stage
                """, me.getId(), plan.deadline(), plan.stayDays(), plan.stage().name());
        return plan;
    }

    @GetMapping("/stays")
    public List<ListingCard> stays(@AuthenticationPrincipal AppUserPrincipal me) {
        var gender = profiles.findById(me.getId()).map(StudentProfile::getGender).orElse(null);
        var options = listings.interimOptions(gender == Gender.FEMALE ? SuitableFor.FEMALE
                : gender == Gender.MALE ? SuitableFor.MALE : null);
        if (gender == Gender.OTHER) {
            return options.stream().filter(card -> card.genderPolicy() == GenderPolicy.ANY).toList();
        }
        return options;
    }
}
