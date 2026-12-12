package edu.pucmm.eict.gec.repository;

import java.util.List;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaEquipoRepository extends JpaRepository<CategoriaEquipo, Long> {

    List<CategoriaEquipo> findAllByOrderByNombreAsc();

    List<CategoriaEquipo> findByHabilitadoTrueOrderByNombreAsc();

    Optional<CategoriaEquipo> findByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
}
