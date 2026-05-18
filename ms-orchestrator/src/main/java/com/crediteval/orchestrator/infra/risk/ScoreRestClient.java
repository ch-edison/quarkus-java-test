package com.crediteval.orchestrator.infra.risk;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "risk-rest")
@Path("/score")
public interface ScoreRestClient {

    @GET
    @Path("/{cedula}")
    @Produces(MediaType.APPLICATION_JSON)
    ScoreResponse getScore(@PathParam("cedula") String cedula);

    record ScoreResponse(String cedula, Integer score) {}
}
