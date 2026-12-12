package edu.pucmm.eict.gec.domain;

import java.time.LocalDateTime;

import jakarta.persistence.*;

/** Una unidad física dentro de un préstamo. */
@Entity
@Table(name = "prestamo_detalle")
public class PrestamoDetalle extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prestamo_id", nullable = false)
    private Prestamo prestamo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipo_serial_id", nullable = false)
    private EquipoSerial equipoSerial;

    @Column(name = "entregado_por", nullable = false, length = 100)
    private String entregadoPor;

    @Column(nullable = false)
    private boolean devuelto;

    @Column(name = "recibido_por", length = 100)
    private String recibidoPor;

    @Column(name = "fecha_devolucion")
    private LocalDateTime fechaDevolucion;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ResultadoDevolucion resultado;

    @Column(length = 500)
    private String nota;

    protected PrestamoDetalle() {
    }

    public PrestamoDetalle(EquipoSerial equipoSerial, String entregadoPor) {
        this.equipoSerial = equipoSerial;
        this.entregadoPor = entregadoPor;
    }

    public Long getId() { return id; }
    public Prestamo getPrestamo() { return prestamo; }
    void setPrestamo(Prestamo prestamo) { this.prestamo = prestamo; }
    public EquipoSerial getEquipoSerial() { return equipoSerial; }
    public String getEntregadoPor() { return entregadoPor; }
    public boolean isDevuelto() { return devuelto; }
    public void setDevuelto(boolean devuelto) { this.devuelto = devuelto; }
    public String getRecibidoPor() { return recibidoPor; }
    public void setRecibidoPor(String recibidoPor) { this.recibidoPor = recibidoPor; }
    public LocalDateTime getFechaDevolucion() { return fechaDevolucion; }
    public void setFechaDevolucion(LocalDateTime fechaDevolucion) { this.fechaDevolucion = fechaDevolucion; }
    public ResultadoDevolucion getResultado() { return resultado; }
    public void setResultado(ResultadoDevolucion resultado) { this.resultado = resultado; }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }
}
