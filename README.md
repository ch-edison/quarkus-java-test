# Credit Evaluation

Mini-ecosistema para evaluar solicitudes de crédito. Un usuario llena un formulario
(cédula, monto, plazo, salario), el sistema consulta un proveedor de riesgos (mock)
para obtener score y deudas, aplica una regla de negocio y persiste la decisión.

---

## 1. Cómo correrlo

Necesitás únicamente **Docker** instalado. No hace falta Java, Node ni Maven en el
host — todo se compila adentro de los contenedores.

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

Probar el endpoint directo con curl:

```bash
curl -X POST http://localhost:8080/v1/credit-evaluations \
  -H "Content-Type: application/json" \
  -d '{"cedula":"1710034065","monto":12000,"anios":5,"salario":5000}'
```

Cédulas ecuatorianas válidas para pruebas: `1710034065`, `0926687856`, `1722334453`.

---

## 2. Arquitectura general

```
┌──────────┐  REST   ┌────────────────┐  REST   ┌────────┐
│ Frontend │ ──────▶ │ ms-orchestrator│ ──────▶ │ms-risk │
│ React+TS │ ◀────── │  Quarkus       │  gRPC   │Quarkus │
└──────────┘         │      ↓Flyway   │ ──────▶ │        │
                     │   Postgres     │         └────────┘
                     └────────────────┘
```

Tres componentes deployables:

| Componente | Puerto | Qué hace | Stack |
|---|---|---|---|
| `frontend/` | 5173 | UI con formulario y tabla de historial | React 19 + Vite + TypeScript |
| `ms-orchestrator/` | 8080 | Orquesta la decisión, valida, persiste | Quarkus 3.35 (Java 21) |
| `ms-risk/` | 8081 REST · 9001 gRPC | Mock del proveedor de riesgos | Quarkus 3.35 (Java 21) |
| `postgres` | 5433 host · 5432 interno | Persistencia de evaluaciones | Postgres 16 |

### ¿Por qué Quarkus y no Spring Boot?

Spring Boot es la elección "obvia" en Java. Elegimos Quarkus porque:

- **Imágenes Docker más chicas y arranque más rápido** (200ms vs 5s) — relevante en
  entornos cloud/serverless.
- **Soporte nativo de gRPC + REST en la misma extensión** sin librerías extra.
- **Dev mode con hot-reload** que incluye recompilación de protos y migraciones — ciclo
  de feedback de segundos.

### ¿Por qué Postgres?

Necesitábamos persistencia transaccional, indexable por cédula y fecha. Cualquier
RDBMS funcionaría; elegimos Postgres por madurez del driver JDBC, tipos nativos
(`UUID`, `TIMESTAMPTZ`), y porque la imagen `postgres:16-alpine` pesa 80MB.

### ¿Por qué Flyway?

Para que el schema esté en archivos `V1__...sql`, **versionados en git**, y se
apliquen automáticamente al arrancar el orquestador. Sin Flyway, el schema vive en
la cabeza de quien tipeó `CREATE TABLE` la primera vez y se va divergiendo entre
ambientes.

---

## 3. Reglas de negocio

### Validación de cédula (Módulo 10 ecuatoriano)

Implementada **dos veces** (frontend y backend) deliberadamente:

- **Cliente** (`frontend/src/validation.ts`): feedback inmediato sin pagar un
  round-trip de 2s al servidor.
- **Servidor** (`ms-orchestrator/.../domain/EcuadorianCedula.java`): autoridad real,
  porque cualquiera puede saltarse el cliente con `curl`.

Reglas del algoritmo:
1. 10 dígitos numéricos
2. Primeros dos = código de provincia (01-24 ó 30)
3. Tercer dígito < 6 (persona natural)
4. Último dígito = check digit calculado por Módulo 10 sobre los primeros 9

### Otras validaciones

Aplicadas con `jakarta.validation` (`@Positive`, `@NotNull`):
- Monto > 0
- Años entre 1 y 30
- Salario > 0

### Decisión (`CreditEvaluationService.java`)

```
APROBADO   si   score > 70   Y   (deudaMensual + cuota) < salario × 0.40
RECHAZADO  en cualquier otro caso
```

donde `cuota = monto / (años × 12)` (mensualidad lineal del nuevo crédito).

> El enunciado original usaba "monto solicitado" en la regla; lo interpretamos como
> "cuota mensual" porque es financieramente coherente con que el formulario pida
> "plazo en años". Sin esa interpretación, el plazo sería un dato muerto en la regla.

En caso de rechazo, el `motivo` se construye explícitamente:
- "Score insuficiente (X<=70)" si falla por score
- "Compromiso mensual ($X, incluyendo cuota del nuevo crédito) supera el 40% del salario ($Y)" si falla por capacidad de pago
- Ambos si fallan los dos

---

## 4. Decisiones técnicas

### REST + gRPC (criterio por endpoint, no por proyecto)

El enunciado pedía elegir REST o gRPC entre microservicios con un fundamento sólido.
En vez de aplicar un único protocolo a todo, **decidimos por endpoint**:

| Endpoint | Protocolo | Justificación |
|---|---|---|
| `GET /score/{cedula}` | REST/JSON | Payload escalar (un `int`). Debuggable con `curl http://ms-risk:8081/score/...`. Un contrato `.proto` para devolver un número sería over-engineering. |
| `GetDebts(cedula)` | gRPC | Payload estructurado (`repeated Debt` con varios campos). El contrato `.proto` previene **schema drift** entre los dos servicios y la serialización binaria es más eficiente para listas. |

**¿Qué es schema drift?** Cuando el equipo dueño del servicio cambia la estructura de
respuesta (renombra un campo, lo elimina, cambia un tipo) y el consumidor no se entera
hasta que algo explota silenciosamente en producción. Con `.proto` versionado y
herramientas como `buf breaking`, un cambio incompatible falla el build en CI antes
de mergearse. Con JSON sin contrato formal, los bugs aparecen recién en runtime.

### Llamadas en paralelo

Las dos llamadas (REST a score + gRPC a debts) se invocan **en paralelo** desde
`RiskGateway` usando `CompletableFuture.allOf(...)`. Como el servidor simula
latencias de 2s (score) y 1.5s (debts), el tiempo total es:

- **Secuencial**: 2s + 1.5s = **3.5s**
- **Paralelo**: max(2s, 1.5s) = **2s** ✅

Verificable haciendo `time curl -X POST .../v1/credit-evaluations ...`.

### Arquitectura interna

#### `ms-orchestrator` — Layered Architecture con dominio aislado

```
src/main/java/com/crediteval/orchestrator/
├── api/              ← Capa de presentación: REST resources, exception mappers, DTOs
├── service/          ← Capa de aplicación: orquesta casos de uso
├── domain/           ← Lógica de negocio pura (Módulo 10), SIN dependencias de framework
└── infra/
    ├── persistence/  ← @Entity + Panache
    └── risk/         ← clientes REST y gRPC + proto
```

#### `ms-risk` — Package-by-adapter

```
src/main/java/com/crediteval/risk/
├── rest/   ← ScoreResource
└── grpc/   ← DebtsGrpcService
```

Sin capa de dominio porque es un mock que devuelve datos aleatorios. Cada adaptador
(REST, gRPC) vive en su propio paquete para evitar mezclar protocolos.

#### `frontend` — React component-driven

Para un formulario + una tabla en una sola vista, agregar capas de estado global o estructura por features sería injustificado.

```
src/
├── App.tsx         ← componente único con useState
├── api.ts          ← capa de transporte (fetch + tipos)
├── validation.ts   ← reglas client-side (incluyendo Módulo 10)
└── App.css
```

### Seguridad

| Riesgo | Mitigación | Dónde |
|---|---|---|
| **SQL Injection** | Hibernate/Panache → prepared statements parametrizados. Cero concatenación de SQL en el código. | `CreditEvaluation.java`, queries vía `Entity.find(...)` |
| **CORS** | Origen restringido al frontend (`http://localhost:5173`), sin wildcard `*`. Métodos y headers explícitos. | `application.properties` → `quarkus.http.cors.*` |
| **Input mal formado** | `@Valid` + Hibernate Validator en el endpoint. Datos inválidos = 400, no 500. | `CreditEvaluationRequest.java` (`@Positive`, `@NotBlank`) |
| **Cédula falsa** | Algoritmo Módulo 10 valida en cliente Y servidor. | `EcuadorianCedula.java` + `validation.ts` |

### Generación de código gRPC

El archivo `.proto` define el contrato; las clases Java se generan
**automáticamente en build-time** por el plugin de Quarkus. No se commitean.

- `ms-risk/src/main/proto/risk.proto` → genera bajo `com.crediteval.risk.grpc.proto`
- `ms-orchestrator/src/main/proto/risk.proto` → genera bajo `com.crediteval.orchestrator.infra.risk.grpc`

Las dos copias del `.proto` son idénticas excepto en el `java_package` (para que no
colisionen si convivieran en el mismo classpath). En producción, este `.proto`
viviría en un repo de contratos compartidos o un Buf Schema Registry — para esta
prueba lo duplicamos por simplicidad.

---

## 5. Cómo levantarlo en modo dev (hot-reload)

Útil si vas a modificar código y querés ver los cambios sin reconstruir contenedores.

```bash
docker compose up postgres                          # solo la BD
cd ms-risk         && ./mvnw quarkus:dev            # terminal 2 — puerto 8081 + 9001
cd ms-orchestrator && ./mvnw quarkus:dev            # terminal 3 — puerto 8080
cd frontend        && npm install && npm run dev    # terminal 4 — puerto 5173
```

En modo dev, Quarkus:
- Reinicia el servicio al salvar cualquier `.java`
- Regenera código gRPC al modificar el `.proto`
- Re-aplica migraciones Flyway al salvar SQL nuevos
- Sirve un dashboard en http://localhost:8080/q/dev/

---

## 6. Tests

```bash
cd ms-orchestrator && ./mvnw test
```

Resultado: **16 tests verdes**, ~10 segundos.

### Tests unitarios — `EcuadorianCedulaTest.java`

6 casos del algoritmo Módulo 10: válidas conocidas, dígito verificador errado,
longitud incorrecta, no-numérica, provincia inválida, null. Corren en ~30ms sin
Quarkus.

### Tests de integración — `CreditEvaluationResourceTest.java`

10 casos del endpoint `POST/GET /v1/credit-evaluations` corriendo contra el stack
real:

- **`@QuarkusTest`** levanta toda la app en memoria.
- **`@QuarkusTestResource(PostgresResource.class)`** arranca un Postgres efímero
  vía **Testcontainers** y le pasa el JDBC URL a Quarkus. Flyway corre las
  migraciones al arrancar. Hibernate valida el schema. Cada test trabaja contra
  una BD real, no contra un mock.
- **`@InjectMock RiskGateway`** mockea las llamadas externas a `ms-risk` con
  Mockito (no dependemos de un servicio externo corriendo).
- **REST-assured** para las aserciones HTTP.

Casos cubiertos:

| Test | Valida |
|---|---|
| `approved_whenScoreAndAffordabilityOk` | 201 APROBADO + persistencia |
| `rejected_whenScoreBelowThreshold` | 201 RECHAZADO con motivo de score |
| `rejected_whenAffordabilityExceeded` | 201 RECHAZADO con motivo de capacidad |
| `rejected_whenBothFail` | 201 RECHAZADO con ambos motivos en el mensaje |
| `badRequest_whenCedulaInvalid` | 400 cuando la cédula falla Módulo 10 |
| `badRequest_whenAmountNegative` | 400 cuando `@Positive` falla |
| `badRequest_whenCedulaTooShort` | 400 cuando la cédula no tiene 10 dígitos |
| `badGateway_whenRiskUnavailable` | 502 cuando `RiskGateway` lanza excepción |
| `list_isEmptyInitially` | GET devuelve `[]` con BD limpia |
| `list_returnsCreatedEvaluations` | GET devuelve evaluaciones ordenadas por fecha desc |

---

## 7. Estructura final

```
.
├── docker-compose.yml         # Orquesta los 4 servicios (postgres + 3 apps)
├── frontend/                  # React + Vite + TypeScript
│   ├── src/
│   ├── Dockerfile             # multi-stage: build con node, sirve con vite preview
│   └── ...
├── ms-orchestrator/           # POST/GET /v1/credit-evaluations
│   ├── src/main/java/         # api / service / domain / infra
│   ├── src/main/proto/        # contrato gRPC (cliente)
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── db/migration/      # SQL versionado de Flyway
│   ├── Dockerfile             # multi-stage: maven build + JRE runtime
│   └── pom.xml
└── ms-risk/                   # GET /score (REST) + DebtsService (gRPC)
    ├── src/main/java/
    ├── src/main/proto/        # contrato gRPC (servidor)
    ├── Dockerfile
    └── pom.xml
```

### Sobre el monorepo

Los tres componentes viven en un único repo para simplificar la evaluación
(`git clone` + `docker compose up`). En producción cada microservicio iría en su
propio repo con pipeline independiente, y el `.proto` viviría en un repo de
contratos compartidos.

### Sobre los Dockerfiles

Cada servicio tiene un `Dockerfile` en su raíz que es **self-contained** —
compila adentro del contenedor, no requiere `mvn package` previo en el host.
Stage 1 (`maven:3.9-eclipse-temurin-21`) buildea, Stage 2 (`eclipse-temurin:21-jre`)
sirve. Eso permite a un evaluador hacer `docker compose up --build` desde cero sin
instalar Java/Maven localmente.
