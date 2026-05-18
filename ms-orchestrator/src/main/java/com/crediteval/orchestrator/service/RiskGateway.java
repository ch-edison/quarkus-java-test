package com.crediteval.orchestrator.service;

import com.crediteval.orchestrator.infra.risk.ScoreRestClient;
import com.crediteval.orchestrator.infra.risk.grpc.DebtsRequest;
import com.crediteval.orchestrator.infra.risk.grpc.DebtsResponse;
import com.crediteval.orchestrator.infra.risk.grpc.DebtsService;
import io.quarkus.grpc.GrpcClient;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@ApplicationScoped
public class RiskGateway {

    private static final Logger LOG = Logger.getLogger(RiskGateway.class);
    private static final ExecutorService EXEC = Executors.newCachedThreadPool();

    @Inject
    @RestClient
    ScoreRestClient scoreClient;

    @GrpcClient("risk")
    DebtsService debtsClient;

    public RiskSnapshot fetchSnapshot(String cedula) {
        CompletableFuture<Integer> scoreFuture = CompletableFuture.supplyAsync(
            () -> scoreClient.getScore(cedula).score(), EXEC);

        CompletableFuture<BigDecimal> debtsFuture = CompletableFuture.supplyAsync(() -> {
            DebtsResponse resp = debtsClient.getDebts(DebtsRequest.newBuilder().setCedula(cedula).build())
                .await().atMost(Duration.ofSeconds(10));
            return BigDecimal.valueOf(resp.getTotalMonthlyPayment());
        }, EXEC);

        try {
            CompletableFuture.allOf(scoreFuture, debtsFuture).get();
            return new RiskSnapshot(scoreFuture.get(), debtsFuture.get());
        } catch (Exception e) {
            LOG.errorf(e, "Error fetching risk snapshot for cedula=%s", cedula);
            throw new RiskGatewayException("Unable to retrieve risk data: " + e.getMessage(), e);
        }
    }

    public record RiskSnapshot(int score, BigDecimal monthlyDebt) {}

    public static class RiskGatewayException extends RuntimeException {
        public RiskGatewayException(String msg, Throwable cause) { super(msg, cause); }
    }
}
