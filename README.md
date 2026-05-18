# Credit Evaluation

Mini-ecosistema para evaluar créditos: frontend → orquestador → servicio de riesgos (mock) → Postgres.

## Cómo correrlo

```bash
docker compose up --build
```

| Servicio | URL |
|---|---|
| Frontend | http://localhost:5173 |
| Orquestador (API) | http://localhost:8080/v1/credit-evaluations |
| Riesgos (REST) | http://localhost:8081/score/{cedula} |
| Postgres | `localhost:5433` · user/pass `crediteval`/`crediteval` · db `credit_eval` |
| Healthcheck | http://localhost:8080/q/health |

Probar el endpoint:

```bash
curl -X POST http://localhost:8080/v1/credit-evaluations \
  -H "Content-Type: application/json" \
  -d '{"cedula":"1710034065","monto":12000,"anios":5,"salario":5000}'
```

Cédulas válidas para pruebas: `1710034065`, `0926687856`, `1722334453`.

## Componentes

```
┌──────────┐  REST   ┌────────────────┐  REST   ┌────────┐
│ Frontend │ ──────▶ │ ms-orchestrator│ ──────▶ │ms-risk │
│ React+TS │ ◀────── │  Quarkus       │  gRPC   │Quarkus │
└──────────┘         │      ↓Flyway   │ ──────▶ │        │
                     │   Postgres     │         └────────┘
                     └────────────────┘
```

| Componente | Puerto | Stack |
|---|---|---|
| `frontend/` | 5173 | React 19 + Vite + TypeScript |
| `ms-orchestrator/` | 8080 | Quarkus 3.35 · Panache · Flyway · gRPC client |
| `ms-risk/` | 8081 REST · 9001 gRPC | Quarkus 3.35 · gRPC server |
| `postgres` | 5433 host · 5432 interno | Postgres 16 |

## Reglas de negocio

1. Validación de cédula ecuatoriana (algoritmo Módulo 10). Ver `EcuadorianCedula.java` + tests.
2. Montos y años validados con `@Positive`.
3. **Decisión**:
   - **APROBADO** si `score > 70` **y** `deudaMensual + cuota < salario × 0.40`
   - **RECHAZADO** en cualquier otro caso, con motivo explícito
   - donde `cuota = monto / (años × 12)`

## Decisiones técnicas

**REST + gRPC entre A y B (no uno solo, criterio por endpoint):**

| Endpoint | Protocolo | Por qué |
|---|---|---|
| `GET /score/{cedula}` | REST/JSON | Payload escalar, debuggable con `curl` |
| `GetDebts(cedula)` | gRPC | Payload estructurado (lista), contrato `.proto` evita schema drift |

Los dos clientes se invocan **en paralelo** desde el orquestador (`CompletableFuture.allOf`) → p95 ≈ 2 s en vez de 3.5 s secuencial.

**Arquitectura interna:**

- `ms-orchestrator`: **Layered** con dominio aislado (`api / service / domain / infra`). El dominio (`EcuadorianCedula`) no tiene dependencias de framework y es testeable solo.
- `ms-risk`: **Package-by-adapter** (`rest/` y `grpc/`). Sin dominio porque es un mock.
- `frontend`: React component-driven con `useState`. Sin Redux/routing porque es una sola vista.

**Seguridad:**

- **SQL Injection**: toda persistencia vía Hibernate/Panache (prepared statements parametrizados, cero concatenación).
- **CORS**: orquestador acepta sólo `http://localhost:5173` (sin wildcard).
- **Validación de input** con `@Valid` + Hibernate Validator en la frontera HTTP.

## Modo dev (hot-reload)

```bash
docker compose up postgres                          # solo la BD
cd ms-risk         && ./mvnw quarkus:dev            # terminal 2
cd ms-orchestrator && ./mvnw quarkus:dev            # terminal 3
cd frontend        && npm install && npm run dev    # terminal 4
```

## Tests

```bash
cd ms-orchestrator && ./mvnw test
```

## Estructura

```
.
├── docker-compose.yml
├── frontend/                  # React + Vite + TypeScript
├── ms-orchestrator/           # POST/GET /v1/credit-evaluations
└── ms-risk/                   # /score (REST) + DebtsService (gRPC)
```
