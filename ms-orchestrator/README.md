# ms-orchestrator

Microservicio A: orquesta la evaluación de crédito.

- Endpoint público: `POST /v1/credit-evaluations` y `GET /v1/credit-evaluations`
- Cliente REST → ms-risk `/score/{cedula}`
- Cliente gRPC → ms-risk `DebtsService.GetDebts`
- Persistencia → PostgreSQL (esquema gestionado por Flyway)
- Validación de cédula ecuatoriana (Módulo 10) + `jakarta.validation`
- CORS configurable por env `CORS_ORIGINS`

## Variables de entorno

| Variable | Default | Descripción |
|---|---|---|
| `QUARKUS_DATASOURCE_JDBC_URL`  | `jdbc:postgresql://localhost:5432/credit_eval` | URL JDBC |
| `QUARKUS_DATASOURCE_USERNAME`  | `crediteval` |  |
| `QUARKUS_DATASOURCE_PASSWORD`  | `crediteval` |  |
| `RISK_REST_URL`                | `http://localhost:8081` | Base URL del ms-risk REST |
| `RISK_GRPC_HOST` / `RISK_GRPC_PORT` | `localhost` / `9001` | Host/puerto del gRPC server de ms-risk |
| `CORS_ORIGINS`                 | `http://localhost:5173` | Origen(es) permitido(s) en CORS |

## Dev

```bash
./mvnw quarkus:dev
```

En modo dev, Quarkus levanta un Postgres efímero vía Dev Services si no hay datasource configurado.

## Build

```bash
./mvnw clean package
```
