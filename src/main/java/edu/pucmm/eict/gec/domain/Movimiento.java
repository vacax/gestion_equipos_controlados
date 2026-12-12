package edu.pucmm.eict.gec.domain;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "movimiento")
public class Movimiento extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMovimiento tipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipo_id", nullable = false)
    private Equipo equipo;

    /** Obligatoria en SALIDA. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipo_serial_id")
    private EquipoSerial equipoSerial;

    @Column(nullable = false)
    private int cantidad;

    @Column(length = 500)
    private String comentario;

    @Column(nullable = false)
    private LocalDateTime fecha;

    protected Movimiento() {
    }

    public Movimiento(TipoMovimiento tipo, Equipo equipo, EquipoSerial equipoSerial, int cantidad,
                      String comentario, LocalDateTime fecha) {
        this.tipo = tipo;
        this.equipo = equipo;
        this.equipoSerial = equipoSerial;
        this.cantidad = cantidad;
        this.comentario = comentario;
        this.fecha = fecha;
    }

    public Long getId() { return id; }
    public TipoMovimiento getTipo() { return tipo; }
    public Equipo getEquipo() { return equipo; }
    public EquipoSerial getEquipoSerial() { return equipoSerial; }
    public int getCantidad() { return cantidad; }
    public String getComentario() { return comentario; }
    public LocalDateTime getFecha() { return fecha; }
}
