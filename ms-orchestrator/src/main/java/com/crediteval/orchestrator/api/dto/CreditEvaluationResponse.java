package com.crediteval.orchestrator.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CreditEvaluationResponse(
    UUID id,
    String cedula,
    BigDecimal monto,
    Integer anios,
    BigDecimal salario,
    Integer score,
    BigDecimal deudaMensual,
    String estado,
    String motivo,
    OffsetDateTime fecha
) {}
