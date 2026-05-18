const API_BASE = (import.meta.env.VITE_API_URL ?? "http://localhost:8080").replace(/\/$/, "");

export type CreditEvaluationRequest = {
  cedula: string;
  monto: number;
  anios: number;
  salario: number;
};

export type CreditEvaluationResponse = {
  id: string;
  cedula: string;
  monto: number;
  anios: number;
  salario: number;
  score: number;
  deudaMensual: number;
  estado: "APROBADO" | "RECHAZADO";
  motivo: string;
  fecha: string;
};

type ApiError = { status: number; message: string };

async function readError(res: Response): Promise<ApiError> {
  try {
    const body = await res.json();
    return { status: res.status, message: body.message ?? res.statusText };
  } catch {
    return { status: res.status, message: res.statusText };
  }
}

export async function createEvaluation(req: CreditEvaluationRequest): Promise<CreditEvaluationResponse> {
  const res = await fetch(`${API_BASE}/v1/credit-evaluations`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(req),
  });
  if (!res.ok) {
    const err = await readError(res);
    throw new Error(err.message);
  }
  return res.json();
}

export async function listEvaluations(): Promise<CreditEvaluationResponse[]> {
  const res = await fetch(`${API_BASE}/v1/credit-evaluations`);
  if (!res.ok) {
    const err = await readError(res);
    throw new Error(err.message);
  }
  return res.json();
}
