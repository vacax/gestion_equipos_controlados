package edu.pucmm.eict.gec.repository;

import java.util.List;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, Long id);

    List<Usuario> findAllByOrderByUsernameAsc();

    /** Usuarios habilitados con el rol dado (R-53: siempre debe quedar un ADMIN). */
    @Query("select count(u) from Usuario u join u.roles r where r = :rol and u.habilitado = true")
    long contarHabilitadosConRol(@Param("rol") Rol rol);
}
