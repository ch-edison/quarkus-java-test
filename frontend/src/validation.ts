// Algoritmo Módulo 10 oficial para cédulas ecuatorianas.
// Espejo de EcuadorianCedula.java en ms-orchestrator — validamos también del lado del
// cliente para dar feedback inmediato sin pagar el round-trip al backend (~2s).
export function isValidEcuadorianCedula(cedula: string): boolean {
  if (!/^\d{10}$/.test(cedula)) return false;

  const province = parseInt(cedula.slice(0, 2), 10);
  if ((province < 1 || province > 24) && province !== 30) return false;

  const thirdDigit = parseInt(cedula[2], 10);
  if (thirdDigit >= 6) return false;

  const coefficients = [2, 1, 2, 1, 2, 1, 2, 1, 2];
  let sum = 0;
  for (let i = 0; i < 9; i++) {
    let product = parseInt(cedula[i], 10) * coefficients[i];
    if (product >= 10) product -= 9;
    sum += product;
  }
  const expected = (10 - (sum % 10)) % 10;
  const actual = parseInt(cedula[9], 10);
  return expected === actual;
}

export type FormErrors = {
  cedula?: string;
  monto?: string;
  anios?: string;
  salario?: string;
};

export function validateForm(form: {
  cedula: string;
  monto: number;
  anios: number;
  salario: number;
}): FormErrors {
  const errors: FormErrors = {};

  if (!form.cedula) {
    errors.cedula = "Ingresá tu cédula";
  } else if (form.cedula.length !== 10) {
    errors.cedula = "La cédula debe tener exactamente 10 dígitos";
  } else if (!isValidEcuadorianCedula(form.cedula)) {
    errors.cedula = "Cédula inválida (no cumple el algoritmo Módulo 10 ecuatoriano)";
  }

  if (!form.monto || form.monto <= 0) {
    errors.monto = "El monto debe ser mayor a cero";
  } else if (form.monto > 1_000_000) {
    errors.monto = "El monto no puede superar $1.000.000";
  }

  if (!form.anios || form.anios < 1) {
    errors.anios = "El plazo mínimo es 1 año";
  } else if (form.anios > 30) {
    errors.anios = "El plazo máximo es 30 años";
  }

  if (!form.salario || form.salario <= 0) {
    errors.salario = "El salario debe ser mayor a cero";
  }

  return errors;
}
