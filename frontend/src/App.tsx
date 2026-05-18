import { useEffect, useState, type FormEvent } from "react";
import {
  createEvaluation,
  listEvaluations,
  type CreditEvaluationRequest,
  type CreditEvaluationResponse,
} from "./api";
import { validateForm, type FormErrors } from "./validation";
import "./App.css";

const emptyForm: CreditEvaluationRequest = {
  cedula: "",
  monto: 0,
  anios: 1,
  salario: 0,
};

function formatMoney(v: number): string {
  return new Intl.NumberFormat("es-EC", { style: "currency", currency: "USD" }).format(v);
}

function formatDate(iso: string): string {
  try {
    return new Date(iso).toLocaleString("es-EC");
  } catch {
    return iso;
  }
}

export default function App() {
  const [form, setForm] = useState<CreditEvaluationRequest>(emptyForm);
  const [errors, setErrors] = useState<FormErrors>({});
  const [touched, setTouched] = useState<Record<keyof FormErrors, boolean>>({
    cedula: false, monto: false, anios: false, salario: false,
  });
  const [loading, setLoading] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [result, setResult] = useState<CreditEvaluationResponse | null>(null);
  const [evaluations, setEvaluations] = useState<CreditEvaluationResponse[]>([]);
  const [historyError, setHistoryError] = useState<string | null>(null);

  async function refreshHistory() {
    try {
      const items = await listEvaluations();
      setEvaluations(items);
      setHistoryError(null);
    } catch (e) {
      setHistoryError(e instanceof Error ? e.message : String(e));
    }
  }

  useEffect(() => {
    void refreshHistory();
  }, []);

  function updateField<K extends keyof CreditEvaluationRequest>(field: K, value: CreditEvaluationRequest[K]) {
    const next = { ...form, [field]: value };
    setForm(next);
    // Re-validamos en vivo, pero sólo mostramos errores de campos ya tocados
    setErrors(validateForm(next));
  }

  function markTouched(field: keyof FormErrors) {
    setTouched((t) => ({ ...t, [field]: true }));
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    // Marca todos como touched para mostrar los errores que aún no se vieron
    setTouched({ cedula: true, monto: true, anios: true, salario: true });
    const formErrors = validateForm(form);
    setErrors(formErrors);
    if (Object.keys(formErrors).length > 0) return;

    setLoading(true);
    setServerError(null);
    setResult(null);
    try {
      const resp = await createEvaluation(form);
      setResult(resp);
      await refreshHistory();
    } catch (err) {
      setServerError(err instanceof Error ? err.message : String(err));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container">
      <header>
        <h1>Evaluación de Crédito</h1>
        <p className="subtitle">Prueba técnica</p>
      </header>

      <section className="card">
        <h2>Nueva solicitud</h2>
        <form onSubmit={handleSubmit} className="form-grid" noValidate>
          <Field
            label="Cédula"
            error={touched.cedula ? errors.cedula : undefined}
          >
            <input
              type="text"
              inputMode="numeric"
              maxLength={10}
              value={form.cedula}
              onChange={(e) => updateField("cedula", e.target.value.replace(/\D/g, ""))}
              onBlur={() => markTouched("cedula")}
              placeholder="1710034065"
              aria-invalid={Boolean(touched.cedula && errors.cedula)}
            />
          </Field>

          <Field
            label="Monto solicitado (USD)"
            error={touched.monto ? errors.monto : undefined}
          >
            <input
              type="number"
              step="0.01"
              value={form.monto || ""}
              onChange={(e) => updateField("monto", parseFloat(e.target.value) || 0)}
              onBlur={() => markTouched("monto")}
              aria-invalid={Boolean(touched.monto && errors.monto)}
            />
          </Field>

          <Field
            label="Tiempo (años)"
            error={touched.anios ? errors.anios : undefined}
          >
            <input
              type="number"
              value={form.anios}
              onChange={(e) => updateField("anios", parseInt(e.target.value, 10) || 0)}
              onBlur={() => markTouched("anios")}
              aria-invalid={Boolean(touched.anios && errors.anios)}
            />
          </Field>

          <Field
            label="Salario mensual (USD)"
            error={touched.salario ? errors.salario : undefined}
          >
            <input
              type="number"
              step="0.01"
              value={form.salario || ""}
              onChange={(e) => updateField("salario", parseFloat(e.target.value) || 0)}
              onBlur={() => markTouched("salario")}
              aria-invalid={Boolean(touched.salario && errors.salario)}
            />
          </Field>

          <button type="submit" disabled={loading} className="primary">
            {loading ? "Evaluando…" : "Evaluar"}
          </button>
        </form>

        {loading && <p className="hint">Consultando score y deudas (~2s)…</p>}

        {serverError && (
          <div className="alert error" role="alert">
            <strong>Error del servidor:</strong> {serverError}
          </div>
        )}

        {result && (
          <div className={`alert ${result.estado === "APROBADO" ? "success" : "warning"}`}>
            <h3>{result.estado}</h3>
            <p>{result.motivo}</p>
            <ul className="result-meta">
              <li>Score: <strong>{result.score}</strong></li>
              <li>Deuda mensual reportada: <strong>{formatMoney(result.deudaMensual)}</strong></li>
              <li>Fecha: {formatDate(result.fecha)}</li>
            </ul>
          </div>
        )}
      </section>

      <section className="card">
        <div className="card-header">
          <h2>Historial de evaluaciones</h2>
          <button onClick={refreshHistory} className="ghost">Refrescar</button>
        </div>
        {historyError && (
          <div className="alert error">No se pudo cargar el historial: {historyError}</div>
        )}
        {!historyError && evaluations.length === 0 && <p className="hint">Aún no hay evaluaciones.</p>}
        {evaluations.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Fecha</th>
                  <th>Cédula</th>
                  <th>Monto</th>
                  <th>Salario</th>
                  <th>Score</th>
                  <th>Deuda mes</th>
                  <th>Estado</th>
                </tr>
              </thead>
              <tbody>
                {evaluations.map((ev) => (
                  <tr key={ev.id}>
                    <td>{formatDate(ev.fecha)}</td>
                    <td>{ev.cedula}</td>
                    <td>{formatMoney(ev.monto)}</td>
                    <td>{formatMoney(ev.salario)}</td>
                    <td>{ev.score}</td>
                    <td>{formatMoney(ev.deudaMensual)}</td>
                    <td>
                      <span className={`badge ${ev.estado === "APROBADO" ? "success" : "warning"}`}>
                        {ev.estado}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}

function Field({
  label,
  error,
  children,
}: {
  label: string;
  error?: string;
  children: React.ReactNode;
}) {
  return (
    <label className={`field ${error ? "field-error" : ""}`}>
      <span className="field-label">{label}</span>
      {children}
      {error && <span className="field-message">{error}</span>}
    </label>
  );
}
