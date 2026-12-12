package edu.pucmm.eict.gec.repository;

import java.util.List;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.PrestamoDetalle;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrestamoDetalleRepository extends JpaRepository<PrestamoDetalle, Long> {

    List<PrestamoDetalle> findByPrestamoIdOrderByIdAsc(Long prestamoId);

    long countByPrestamoIdAndDevueltoFalse(Long prestamoId);

    /** Detalles no devueltos de unidades del equipo, con préstamo y unidad ya cargados (R-44). */
    @Query("""
            select d from PrestamoDetalle d
                join fetch d.prestamo p
                join fetch d.equipoSerial s
            where s.equipo.id = :equipoId and d.devuelto = false
            order by p.fechaLimite asc, d.id asc
            """)
    List<PrestamoDetalle> pendientesPorEquipo(@Param("equipoId") Long equipoId);

    /** Detalle pendiente (no devuelto) de una unidad, si está prestada (R-45). */
    @Query("""
            select d from PrestamoDetalle d
                join fetch d.prestamo
            where d.equipoSerial.id = :serialId and d.devuelto = false
            """)
    Optional<PrestamoDetalle> pendientePorSerial(@Param("serialId") Long serialId);
}
