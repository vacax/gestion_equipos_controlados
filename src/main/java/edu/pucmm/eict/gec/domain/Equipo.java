package edu.pucmm.eict.gec.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "equipo")
public class Equipo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private CategoriaEquipo categoria;

    /** true = cada unidad trae el serial del fabricante; false = el sistema genera los seriales. */
    @Column(name = "requiere_serial", nullable = false)
    private boolean requiereSerial;

    @Column(nullable = false)
    private boolean habilitado = true;

    protected Equipo() {
    }

    public Equipo(String nombre, CategoriaEquipo categoria, boolean requiereSerial) {
        this.nombre = nombre;
        this.categoria = categoria;
        this.requiereSerial = requiereSerial;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public CategoriaEquipo getCategoria() { return categoria; }
    public void setCategoria(CategoriaEquipo categoria) { this.categoria = categoria; }
    public boolean isRequiereSerial() { return requiereSerial; }
    public void setRequiereSerial(boolean requiereSerial) { this.requiereSerial = requiereSerial; }
    public boolean isHabilitado() { return habilitado; }
    public void setHabilitado(boolean habilitado) { this.habilitado = habilitado; }
}
