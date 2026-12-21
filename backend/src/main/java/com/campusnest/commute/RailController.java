package com.campusnest.commute;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.common.error.ApiException;
import com.campusnest.commute.RailNetworkService.AdminView;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** B9: nearest stations (public) and the planner's times (admin). */
@RestController
public class RailController {

    private final RailNetworkService rail;

    public RailController(RailNetworkService rail) {
        this.rail = rail;
    }

    /** Up to 3 stations near a point, with walking time and lines (also used by B22 auto-fill). */
    @GetMapping("/api/v1/rail/nearest")
    public List<RailNetwork.Nearby> nearest(@RequestParam double lat, @RequestParam double lng) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw ApiException.badRequest("INVALID_PARAMETER", "That is not a valid map point.");
        }
        return rail.network().nearest(lat, lng, 3);
    }

    @GetMapping("/api/v1/admin/rail")
    public AdminView admin() {
        return rail.adminView();
    }

    public record SettingsBody(@NotNull @Min(0) @Max(30) Integer firstWaitMinutes,
            @NotNull @Min(0) @Max(30) Integer changeMinutes, @NotNull @Min(5) @Max(40) Integer maxWalkMinutes) {
    }

    @PutMapping("/api/v1/admin/rail/settings")
    public AdminView settings(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody SettingsBody b) {
        return rail.updateSettings(me.getId(), b.firstWaitMinutes(), b.changeMinutes(), b.maxWalkMinutes());
    }

    public record LineBody(@NotNull @DecimalMin("1.0") @DecimalMax("10.0") BigDecimal minutesPerStop) {
    }

    @PutMapping("/api/v1/admin/rail/lines/{code}")
    public AdminView line(@PathVariable String code, @Valid @RequestBody LineBody b) {
        return rail.updateLine(code, b.minutesPerStop().setScale(1, java.math.RoundingMode.HALF_UP));
    }

    /** minutes null = forget the measured time and go back to the estimate. */
    public record SegmentBody(@NotNull Long stationA, @NotNull Long stationB,
            @DecimalMin("0.5") @DecimalMax("30.0") BigDecimal minutes) {
    }

    @PutMapping("/api/v1/admin/rail/segments")
    public AdminView segment(@AuthenticationPrincipal AppUserPrincipal me, @Valid @RequestBody SegmentBody b) {
        return rail.setSegment(me.getId(), b.stationA(), b.stationB(),
                b.minutes() == null ? null : b.minutes().setScale(1, java.math.RoundingMode.HALF_UP));
    }
}
