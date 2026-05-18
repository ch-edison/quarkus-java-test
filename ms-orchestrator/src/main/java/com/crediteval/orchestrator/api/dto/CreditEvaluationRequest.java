package com.crediteval.orchestrator.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CreditEvaluationRequest(
    @NotBlank String cedula,
    @NotNull @Positive BigDecimal monto,
    @NotNull @Positive Integer anios,
    @NotNull @Positive BigDecimal salario
) {}
