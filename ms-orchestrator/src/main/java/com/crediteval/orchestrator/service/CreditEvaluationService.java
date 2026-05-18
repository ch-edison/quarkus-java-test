package com.crediteval.orchestrator.service;

import com.crediteval.orchestrator.api.dto.CreditEvaluationRequest;
import com.crediteval.orchestrator.api.dto.CreditEvaluationResponse;
import com.crediteval.orchestrator.domain.EcuadorianCedula;
import com.crediteval.orchestrator.infra.persistence.CreditEvaluation;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class CreditEvaluationService {

    private static final BigDecimal SALARY_AFFORDABILITY = new BigDecimal("0.40");
    private static final int APPROVAL_SCORE_THRESHOLD = 70;

    @Inject
    RiskGateway riskGateway;

    @Transactional
    public CreditEvaluationResponse evaluate(CreditEvaluationRequest req) {
        if (!EcuadorianCedula.isValid(req.cedula())) {
            throw new BadRequestException("Cédula inválida: no cumple el algoritmo Módulo 10 ecuatoriano.");
        }

        RiskGateway.RiskSnapshot snapshot = riskGateway.fetchSnapshot(req.cedula());

        BigDecimal monthlyDebt = snapshot.monthlyDebt();
        BigDecimal monthlyInstallment = req.monto()
            .divide(BigDecimal.valueOf(req.anios() * 12L), 2, RoundingMode.HALF_UP);
        BigDecimal affordabilityCeiling = req.salario().multiply(SALARY_AFFORDABILITY);
        BigDecimal totalCommitment = monthlyDebt.add(monthlyInstallment);

        boolean scoreOk = snapshot.score() > APPROVAL_SCORE_THRESHOLD;
        boolean affordabilityOk = totalCommitment.compareTo(affordabilityCeiling) < 0;
        boolean approved = scoreOk && affordabilityOk;

        String estado = approved ? "APROBADO" : "RECHAZADO";
        String motivo = approved
            ? "Score y capacidad de pago dentro de los umbrales."
            : buildRejectionReason(scoreOk, affordabilityOk, snapshot.score(), totalCommitment, affordabilityCeiling);

        CreditEvaluation entity = new CreditEvaluation();
        entity.id = UUID.randomUUID();
        entity.cedula = req.cedula();
        entity.monto = req.monto();
        entity.anios = req.anios();
        entity.salario = req.salario();
        entity.score = snapshot.score();
        entity.deudaMensual = monthlyDebt.setScale(2, RoundingMode.HALF_UP);
        entity.estado = estado;
        entity.motivo = motivo;
        entity.fecha = OffsetDateTime.now();
        entity.persist();

        return toResponse(entity);
    }

    public List<CreditEvaluationResponse> listAll() {
        return CreditEvaluation.<CreditEvaluation>listAll(Sort.by("fecha").descending())
            .stream()
            .map(CreditEvaluationService::toResponse)
            .toList();
    }

    private static String buildRejectionReason(boolean scoreOk, boolean affordOk,
                                               int score, BigDecimal commitment, BigDecimal ceiling) {
        StringBuilder sb = new StringBuilder();
        if (!scoreOk) sb.append("Score insuficiente (").append(score).append("<=70). ");
        if (!affordOk) sb.append("Compromiso mensual ($").append(commitment).append(", incluyendo la cuota del nuevo crédito) supera el 40% del salario ($").append(ceiling).append(").");
        return sb.toString().trim();
    }

    private static CreditEvaluationResponse toResponse(CreditEvaluation e) {
        return new CreditEvaluationResponse(
            e.id, e.cedula, e.monto, e.anios, e.salario, e.score,
            e.deudaMensual, e.estado, e.motivo, e.fecha
        );
    }
}
