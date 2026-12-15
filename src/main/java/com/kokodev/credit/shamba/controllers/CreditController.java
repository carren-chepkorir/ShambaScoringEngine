package com.kokodev.credit.shamba.controllers;

import com.kokodev.credit.shamba.dtos.ScoreRequest;
import com.kokodev.credit.shamba.dtos.ScoreResponse;
import com.kokodev.credit.shamba.services.CreditAssessmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/credit")
@RequiredArgsConstructor
public class CreditController {

    private final CreditAssessmentService assessmentService;

    /** Score a loan request. Invalid input returns 400 with field errors. */
    @PostMapping("/score")
    public ScoreResponse score(@Valid @RequestBody ScoreRequest request) {
        return assessmentService.assess(request);
    }
}
