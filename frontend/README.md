# frontend

UI mínima para la prueba: React 19 + Vite 8 + TypeScript.

- Formulario: cédula, monto, años, salario
- Validación HTML5 + sanitización numérica de la cédula
- Llama a `POST /v1/credit-evaluations` y refresca el historial
- Maneja estados de carga, éxito y error

## Variables

| Variable | Default | Descripción |
|---|---|---|
| `VITE_API_URL` | `http://localhost:8080` | Base URL del orquestador |

## Dev

```bash
npm install
npm run dev
```

## Build

```bash
npm run build
```
