package edu.pucmm.eict.gec.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

@Entity
@Table(name = "prestamo")
public class Prestamo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre_estudiante", nullable = false, length = 150)
    private String nombreEstudiante;

    @Column(name = "matricula_estudiante", nullable = false, length = 20)
    private String matriculaEstudiante;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDate fechaSolicitud;

    /** Fecha en que debe devolver. */
    @Column(name = "fecha_limite", nullable = false)
    private LocalDate fechaLimite;

    @Column(length = 1000)
    private String observacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPrestamo estado = EstadoPrestamo.PRESTADO;

    @OneToMany(mappedBy = "prestamo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<PrestamoDetalle> detalles = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private long version;

    protected Prestamo() {
    }

    public Prestamo(String nombreEstudiante, String matriculaEstudiante, LocalDate fechaSolicitud,
                    LocalDate fechaLimite, String observacion) {
        this.nombreEstudiante = nombreEstudiante;
        this.matriculaEstudiante = matriculaEstudiante;
        this.fechaSolicitud = fechaSolicitud;
        this.fechaLimite = fechaLimite;
        this.observacion = observacion;
    }

    public void agregarDetalle(PrestamoDetalle detalle) {
        detalles.add(detalle);
        detalle.setPrestamo(this);
    }

    public Long getId() { return id; }
    public String getNombreEstudiante() { return nombreEstudiante; }
    public void setNombreEstudiante(String nombreEstudiante) { this.nombreEstudiante = nombreEstudiante; }
    public String getMatriculaEstudiante() { return matriculaEstudiante; }
    public void setMatriculaEstudiante(String matriculaEstudiante) { this.matriculaEstudiante = matriculaEstudiante; }
    public LocalDate getFechaSolicitud() { return fechaSolicitud; }
    public void setFechaSolicitud(LocalDate fechaSolicitud) { this.fechaSolicitud = fechaSolicitud; }
    public LocalDate getFechaLimite() { return fechaLimite; }
    public void setFechaLimite(LocalDate fechaLimite) { this.fechaLimite = fechaLimite; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
    public EstadoPrestamo getEstado() { return estado; }
    public void setEstado(EstadoPrestamo estado) { this.estado = estado; }
    public List<PrestamoDetalle> getDetalles() { return detalles; }
    public long getVersion() { return version; }
}
