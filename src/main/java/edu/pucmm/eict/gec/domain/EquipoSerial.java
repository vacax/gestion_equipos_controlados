package edu.pucmm.eict.gec.domain;

import jakarta.persistence.*;

/** Unidad física de un equipo. */
@Entity
@Table(name = "equipo_serial")
public class EquipoSerial extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipo_id", nullable = false)
    private Equipo equipo;

    @Column(nullable = false, length = 100)
    private String serial;

    @Column(nullable = false)
    private boolean generado;

    /** Movimiento de ENTRADA que registró la unidad (R-16). Null en las unidades anteriores a la migración V2. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "movimiento_entrada_id")
    private Movimiento movimientoEntrada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoEquipo estado = EstadoEquipo.BUENO;

    @Column(nullable = false)
    private boolean prestado;

    /** false = dada de baja. */
    @Column(nullable = false)
    private boolean habilitado = true;

    @Version
    @Column(nullable = false)
    private long version;

    protected EquipoSerial() {
    }

    public EquipoSerial(Equipo equipo, String serial, boolean generado) {
        this.equipo = equipo;
        this.serial = serial;
        this.generado = generado;
    }

    /** Habilitada, en buen estado y no prestada. */
    public boolean estaDisponible() {
        return habilitado && estado == EstadoEquipo.BUENO && !prestado;
    }

    public Long getId() { return id; }
    public Equipo getEquipo() { return equipo; }
    public String getSerial() { return serial; }
    public boolean isGenerado() { return generado; }
    public Movimiento getMovimientoEntrada() { return movimientoEntrada; }
    public void setMovimientoEntrada(Movimiento movimientoEntrada) { this.movimientoEntrada = movimientoEntrada; }
    public EstadoEquipo getEstado() { return estado; }
    public void setEstado(EstadoEquipo estado) { this.estado = estado; }
    public boolean isPrestado() { return prestado; }
    public void setPrestado(boolean prestado) { this.prestado = prestado; }
    public boolean isHabilitado() { return habilitado; }
    public void setHabilitado(boolean habilitado) { this.habilitado = habilitado; }
    public long getVersion() { return version; }
}
