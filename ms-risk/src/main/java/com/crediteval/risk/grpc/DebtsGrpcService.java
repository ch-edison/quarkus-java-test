package com.crediteval.risk.grpc;

import com.crediteval.risk.grpc.proto.Debt;
import com.crediteval.risk.grpc.proto.DebtsRequest;
import com.crediteval.risk.grpc.proto.DebtsResponse;
import com.crediteval.risk.grpc.proto.DebtsService;
import io.quarkus.grpc.GrpcService;
import io.smallrye.mutiny.Uni;
import org.jboss.logging.Logger;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

@GrpcService
public class DebtsGrpcService implements DebtsService {

    private static final Logger LOG = Logger.getLogger(DebtsGrpcService.class);
    private static final Duration SIMULATED_LATENCY = Duration.ofMillis(1_500);

    private static final String[] ENTITIES = {
        "Banco Pichincha", "Banco Guayaquil", "Diners Club",
        "CooperaTodo", "Banco Pacifico", "Produbanco"
    };

    @Override
    public Uni<DebtsResponse> getDebts(DebtsRequest request) {
        String cedula = request.getCedula();
        LOG.infof("Computing debts for cedula=%s (simulating %dms latency)", cedula, SIMULATED_LATENCY.toMillis());

        int debtsCount = ThreadLocalRandom.current().nextInt(0, 4);
        List<Debt> debts = IntStream.range(0, debtsCount)
            .mapToObj(i -> Debt.newBuilder()
                .setEntity(ENTITIES[ThreadLocalRandom.current().nextInt(ENTITIES.length)])
                .setMonthlyPayment(round2(ThreadLocalRandom.current().nextDouble(50, 800)))
                .setTotalBalance(round2(ThreadLocalRandom.current().nextDouble(500, 15_000)))
                .build())
            .toList();

        double totalMonthly = debts.stream().mapToDouble(Debt::getMonthlyPayment).sum();

        DebtsResponse response = DebtsResponse.newBuilder()
            .setCedula(cedula)
            .addAllDebts(debts)
            .setTotalMonthlyPayment(round2(totalMonthly))
            .build();

        return Uni.createFrom().item(response).onItem().delayIt().by(SIMULATED_LATENCY);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
