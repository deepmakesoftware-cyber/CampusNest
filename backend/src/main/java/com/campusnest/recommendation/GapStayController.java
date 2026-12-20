package com.campusnest.recommendation;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.recommendation.GapStayService.GapStayPlan;

@RestController
public class GapStayController {

    private final GapStayService service;

    public GapStayController(GapStayService service) {
        this.service = service;
    }

    /** GET /api/v1/student/gap-stay?listingId=&roomId=&arriveOn=2027-01-02&moveInOn=2027-01-17 (all optional). */
    @GetMapping("/api/v1/student/gap-stay")
    public GapStayPlan plan(@AuthenticationPrincipal AppUserPrincipal me,
            @RequestParam(required = false) Long listingId,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate arriveOn,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate moveInOn) {
        return service.plan(me.getId(), listingId, roomId, arriveOn, moveInOn);
    }
}
