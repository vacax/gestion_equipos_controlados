package edu.pucmm.eict.gec.domain;

import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.*;

@Entity
@Table(name = "usuario")
public class Usuario extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(length = 150)
    private String email;

    /** Hash BCrypt. */
    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false)
    private boolean habilitado = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "usuario_rol", joinColumns = @JoinColumn(name = "usuario_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false, length = 50)
    private Set<Rol> roles = EnumSet.noneOf(Rol.class);

    protected Usuario() {
    }

    public Usuario(String username, String nombre, String email, String password, Set<Rol> roles) {
        this.username = username;
        this.nombre = nombre;
        this.email = email;
        this.password = password;
        setRoles(roles);
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public boolean isHabilitado() { return habilitado; }
    public void setHabilitado(boolean habilitado) { this.habilitado = habilitado; }
    public Set<Rol> getRoles() { return roles; }

    public void setRoles(Set<Rol> nuevos) {
        roles.clear();
        if (nuevos != null) {
            roles.addAll(nuevos);
        }
    }
}
