package edu.pucmm.eict.gec.repository;

import edu.pucmm.eict.gec.domain.Movimiento;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    /** Más recientes primero. */
    @EntityGraph(attributePaths = {"equipo", "equipoSerial"})
    Page<Movimiento> findAllByOrderByFechaDescIdDesc(Pageable pageable);
}
