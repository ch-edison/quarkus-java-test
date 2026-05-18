package com.crediteval.orchestrator;

import com.crediteval.orchestrator.infra.persistence.CreditEvaluation;
import com.crediteval.orchestrator.service.RiskGateway;
import com.crediteval.orchestrator.service.RiskGateway.RiskSnapshot;
import io.quarkus.test.InjectMock;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import jakarta.transaction.UserTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@QuarkusTest
@QuarkusTestResource(PostgresResource.class)
class CreditEvaluationResourceTest {

    private static final String ENDPOINT = "/v1/credit-evaluations";

    @InjectMock
    RiskGateway riskGateway;

    @Inject
    UserTransaction tx;

    @BeforeEach
    void cleanDatabase() throws Exception {
        // Clean state between tests so the history endpoint assertions are deterministic.
        tx.begin();
        CreditEvaluation.deleteAll();
        tx.commit();
    }

    // ───────────────────────────── happy path ─────────────────────────────

    @Test
    @DisplayName("POST: cédula válida, score alto y cuota baja → 201 APROBADO")
    void approved_whenScoreAndAffordabilityOk() {
        // Score 95 > 70 ✓; cuota = 12000/(5*12) = 200, deuda = 0, total = 200 < 5000*0.40 = 2000 ✓
        mockRiskSnapshot(95, BigDecimal.ZERO);

        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"1710034065","monto":12000,"anios":5,"salario":5000}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(201)
            .body("estado", equalTo("APROBADO"))
            .body("score", equalTo(95))
            .body("cedula", equalTo("1710034065"))
            .body("id", notNullValue())
            .body("fecha", notNullValue());
    }

    // ───────────────────────── business rule rejections ─────────────────────

    @Test
    @DisplayName("POST: score bajo → 201 RECHAZADO con motivo de score")
    void rejected_whenScoreBelowThreshold() {
        mockRiskSnapshot(40, BigDecimal.ZERO);

        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"1710034065","monto":12000,"anios":5,"salario":5000}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(201)
            .body("estado", equalTo("RECHAZADO"))
            .body("motivo", containsString("Score insuficiente"));
    }

    @Test
    @DisplayName("POST: cuota + deuda > 40% salario → 201 RECHAZADO con motivo de capacidad")
    void rejected_whenAffordabilityExceeded() {
        // Score 90 ok, pero cuota=2500 + deuda=0 = 2500 > 5000*0.40 = 2000
        mockRiskSnapshot(90, BigDecimal.ZERO);

        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"1710034065","monto":60000,"anios":2,"salario":5000}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(201)
            .body("estado", equalTo("RECHAZADO"))
            .body("motivo", containsString("Compromiso mensual"));
    }

    @Test
    @DisplayName("POST: ambas fallan → 201 RECHAZADO con ambos motivos")
    void rejected_whenBothFail() {
        mockRiskSnapshot(20, new BigDecimal("3000"));

        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"1710034065","monto":60000,"anios":2,"salario":5000}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(201)
            .body("estado", equalTo("RECHAZADO"))
            .body("motivo", containsString("Score insuficiente"))
            .body("motivo", containsString("Compromiso mensual"));
    }

    // ───────────────────────── input validation (400s) ─────────────────────

    @Test
    @DisplayName("POST: cédula que no pasa Módulo 10 → 400")
    void badRequest_whenCedulaInvalid() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"1234567890","monto":1000,"anios":3,"salario":2500}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(400)
            .body("message", containsString("Módulo 10"));
    }

    @Test
    @DisplayName("POST: monto negativo → 400 por @Positive")
    void badRequest_whenAmountNegative() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"1710034065","monto":-100,"anios":3,"salario":2500}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(400);
    }

    @Test
    @DisplayName("POST: cédula con menos de 10 dígitos → 400")
    void badRequest_whenCedulaTooShort() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"123","monto":1000,"anios":3,"salario":2500}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(400);
    }

    // ───────────────────────── infra failure ─────────────────────

    @Test
    @DisplayName("POST: RiskGateway falla → 502 Bad Gateway")
    void badGateway_whenRiskUnavailable() {
        when(riskGateway.fetchSnapshot(anyString()))
            .thenThrow(new RiskGateway.RiskGatewayException("connection refused", new RuntimeException()));

        given()
            .contentType(ContentType.JSON)
            .body("""
                {"cedula":"1710034065","monto":1000,"anios":3,"salario":2500}
                """)
        .when()
            .post(ENDPOINT)
        .then()
            .statusCode(502)
            .body("message", containsString("Servicio de riesgos"));
    }

    // ───────────────────────── GET list ─────────────────────

    @Test
    @DisplayName("GET: lista vacía cuando no hay evaluaciones")
    void list_isEmptyInitially() {
        given()
        .when()
            .get(ENDPOINT)
        .then()
            .statusCode(200)
            .body("size()", is(0));
    }

    @Test
    @DisplayName("GET: lista contiene las evaluaciones creadas, ordenadas por fecha desc")
    void list_returnsCreatedEvaluations() throws InterruptedException {
        mockRiskSnapshot(95, BigDecimal.ZERO);

        // POST 1
        given().contentType(ContentType.JSON)
            .body("{\"cedula\":\"1710034065\",\"monto\":1000,\"anios\":3,\"salario\":5000}")
            .post(ENDPOINT).then().statusCode(201);

        Thread.sleep(20);  // garantiza diferencia de timestamp

        // POST 2
        given().contentType(ContentType.JSON)
            .body("{\"cedula\":\"0926687856\",\"monto\":2000,\"anios\":3,\"salario\":5000}")
            .post(ENDPOINT).then().statusCode(201);

        given()
        .when()
            .get(ENDPOINT)
        .then()
            .statusCode(200)
            .body("size()", is(2))
            // El más reciente primero (fecha desc)
            .body("[0].cedula", equalTo("0926687856"))
            .body("[1].cedula", equalTo("1710034065"));
    }

    // ───────────────────────── helpers ─────────────────────

    private void mockRiskSnapshot(int score, BigDecimal monthlyDebt) {
        when(riskGateway.fetchSnapshot(anyString()))
            .thenReturn(new RiskSnapshot(score, monthlyDebt));
    }
}
