package edu.pucmm.eict.gec.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "categoria_equipo")
public class CategoriaEquipo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false)
    private boolean habilitado = true;

    protected CategoriaEquipo() {
    }

    public CategoriaEquipo(String nombre) {
        this.nombre = nombre;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public boolean isHabilitado() { return habilitado; }
    public void setHabilitado(boolean habilitado) { this.habilitado = habilitado; }
}
