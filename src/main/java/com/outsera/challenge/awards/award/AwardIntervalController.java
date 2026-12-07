package com.outsera.challenge.awards.award;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/awards")
public class AwardIntervalController {

    private final AwardIntervalService service;

    public AwardIntervalController(AwardIntervalService service) {
        this.service = service;
    }

    @GetMapping("/intervals")
    public AwardIntervalsResponse intervals() {
        return service.calculate();
    }
}
