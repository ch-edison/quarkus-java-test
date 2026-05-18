package com.crediteval.risk.rest;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.jboss.logging.Logger;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Path("/score")
public class ScoreResource {

    private static final Logger LOG = Logger.getLogger(ScoreResource.class);
    private static final long SIMULATED_LATENCY_MS = 2_000L;

    @GET
    @Path("/{cedula}")
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> getScore(@PathParam("cedula") String cedula) throws InterruptedException {
        LOG.infof("Computing score for cedula=%s (simulating %dms latency)", cedula, SIMULATED_LATENCY_MS);
        Thread.sleep(SIMULATED_LATENCY_MS);
        int score = ThreadLocalRandom.current().nextInt(0, 101);
        return Map.of(
            "cedula", cedula,
            "score", score
        );
    }
}
