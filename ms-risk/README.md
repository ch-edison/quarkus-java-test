# ms-risk

Microservicio B: mock del proveedor de riesgos.

- `GET /score/{cedula}` (REST) → score 0-100 aleatorio, latencia simulada 2 s
- `risk.DebtsService/GetDebts` (gRPC) → lista de deudas + total mensual, latencia 1.5 s

Ambos endpoints son intencionalmente lentos para validar el manejo de concurrencia
en el orquestador (que los invoca en paralelo).

## Puertos

- HTTP: 8081
- gRPC: 9001 (plaintext / h2c)

## Dev

```bash
./mvnw quarkus:dev
```
