package com.campusnest.roommate;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;
import com.campusnest.roommate.ConflictSimulationService.SimulationView;
import com.campusnest.roommate.ConflictSimulationService.WhatIf;
import com.campusnest.roommate.RoommateTypes.SleepSchedule;
import com.campusnest.roommate.RoommateTypes.StudyEnvironment;

/** B20 anticipated-conflict simulator. STUDENT area only (/api/v1/student/**). */
@RestController
@RequestMapping("/api/v1/student/roommates/simulate")
public class ConflictSimulationController {

    private final ConflictSimulationService service;

    public ConflictSimulationController(ConflictSimulationService service) {
        this.service = service;
    }

    /** Optional parameters change the viewer's own habits for this run only ("what if I slept earlier?"). */
    @GetMapping("/{userId}")
    public SimulationView simulate(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Long userId,
            @RequestParam(required = false) SleepSchedule sleep, @RequestParam(required = false) StudyEnvironment study,
            @RequestParam(required = false) Integer guests, @RequestParam(required = false) Integer cleanliness) {
        return service.simulate(me.getId(), userId, new WhatIf(sleep, study, guests, cleanliness));
    }
}
