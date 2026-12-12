package edu.pucmm.eict.gec.repository;

import java.util.List;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.Movimiento;
import edu.pucmm.eict.gec.domain.TipoMovimiento;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    /** Más recientes primero. */
    @EntityGraph(attributePaths = {"equipo", "equipoSerial"})
    Page<Movimiento> findAllByOrderByFechaDescIdDesc(Pageable pageable);

    /** Movimiento con equipo, categoría y unidad cargados (constancias, R-63 y R-64). */
    @Query("""
            select m from Movimiento m
                join fetch m.equipo e
                join fetch e.categoria
                left join fetch m.equipoSerial
            where m.id = :id
            """)
    Optional<Movimiento> findConDetalleById(@Param("id") Long id);

    /** Movimientos de un tipo sobre una unidad, el más antiguo primero (R-46). */
    List<Movimiento> findByEquipoSerialIdAndTipoOrderByIdAsc(Long equipoSerialId, TipoMovimiento tipo);
}
