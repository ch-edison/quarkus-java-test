package com.crediteval.orchestrator.infra.persistence;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "credit_evaluations")
public class CreditEvaluation extends PanacheEntityBase {

    @Id
    @Column(nullable = false, updatable = false)
    public UUID id;

    @Column(nullable = false, length = 10)
    public String cedula;

    @Column(nullable = false, precision = 14, scale = 2)
    public BigDecimal monto;

    @Column(nullable = false)
    public Integer anios;

    @Column(nullable = false, precision = 14, scale = 2)
    public BigDecimal salario;

    @Column(nullable = false)
    public Integer score;

    @Column(name = "deuda_mensual", nullable = false, precision = 14, scale = 2)
    public BigDecimal deudaMensual;

    @Column(nullable = false, length = 16)
    public String estado;

    @Column(length = 256)
    public String motivo;

    @Column(nullable = false)
    public OffsetDateTime fecha;
}
