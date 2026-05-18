CREATE TABLE IF NOT EXISTS credit_evaluations (
    id              UUID            PRIMARY KEY,
    cedula          VARCHAR(10)     NOT NULL,
    monto           NUMERIC(14, 2)  NOT NULL,
    anios           INTEGER         NOT NULL,
    salario         NUMERIC(14, 2)  NOT NULL,
    score           INTEGER         NOT NULL,
    deuda_mensual   NUMERIC(14, 2)  NOT NULL,
    estado          VARCHAR(16)     NOT NULL,
    motivo          VARCHAR(256),
    fecha           TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_credit_evaluations_cedula ON credit_evaluations (cedula);
CREATE INDEX IF NOT EXISTS idx_credit_evaluations_fecha ON credit_evaluations (fecha DESC);
