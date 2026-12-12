package com.banksepah.corebanking.controller;

import com.banksepah.corebanking.dto.risk.DefaultPredictionResponse;
import com.banksepah.corebanking.service.DefaultPredictionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/loans/{loanId}/default-prediction")
@RequiredArgsConstructor
public class DefaultPredictionController {

    private final DefaultPredictionService predictionService;

    @GetMapping
    public DefaultPredictionResponse getPrediction(@PathVariable("loanId") UUID loanId) {
        return predictionService.getPrediction(loanId);
    }

    @PostMapping
    public DefaultPredictionResponse applyPrediction(@PathVariable("loanId") UUID loanId) {
        return predictionService.applyPrediction(loanId);
    }
}
