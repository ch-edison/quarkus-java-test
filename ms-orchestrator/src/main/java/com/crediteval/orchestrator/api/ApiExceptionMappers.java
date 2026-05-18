package com.crediteval.orchestrator.api;

import com.crediteval.orchestrator.service.RiskGateway;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.stream.Collectors;

public class ApiExceptionMappers {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMappers.class);

    @Provider
    public static class BadRequestMapper implements ExceptionMapper<BadRequestException> {
        @Override
        public Response toResponse(BadRequestException ex) {
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(errorBody(400, ex.getMessage()))
                .build();
        }
    }

    @Provider
    public static class ValidationMapper implements ExceptionMapper<ConstraintViolationException> {
        @Override
        public Response toResponse(ConstraintViolationException ex) {
            String msg = ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + " " + v.getMessage())
                .collect(Collectors.joining("; "));
            return Response.status(Response.Status.BAD_REQUEST)
                .entity(errorBody(400, msg))
                .build();
        }
    }

    @Provider
    public static class RiskGatewayMapper implements ExceptionMapper<RiskGateway.RiskGatewayException> {
        @Override
        public Response toResponse(RiskGateway.RiskGatewayException ex) {
            LOG.errorf(ex, "Risk gateway failure");
            return Response.status(Response.Status.BAD_GATEWAY)
                .entity(errorBody(502, "Servicio de riesgos no disponible"))
                .build();
        }
    }

    private static Map<String, Object> errorBody(int status, String message) {
        return Map.of(
            "timestamp", OffsetDateTime.now().toString(),
            "status", status,
            "message", message
        );
    }
}
