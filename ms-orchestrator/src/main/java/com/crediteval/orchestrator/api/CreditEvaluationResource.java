package com.crediteval.orchestrator.api;

import com.crediteval.orchestrator.api.dto.CreditEvaluationRequest;
import com.crediteval.orchestrator.api.dto.CreditEvaluationResponse;
import com.crediteval.orchestrator.service.CreditEvaluationService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;

@Path("/v1/credit-evaluations")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CreditEvaluationResource {

    @Inject
    CreditEvaluationService service;

    @POST
    public Response create(@Valid CreditEvaluationRequest req) {
        CreditEvaluationResponse resp = service.evaluate(req);
        return Response.status(Response.Status.CREATED).entity(resp).build();
    }

    @GET
    public List<CreditEvaluationResponse> list() {
        return service.listAll();
    }
}
