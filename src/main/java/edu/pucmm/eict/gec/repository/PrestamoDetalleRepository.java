package edu.pucmm.eict.gec.repository;

import java.util.Collection;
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

    /** Total y pendientes de varios préstamos en UNA consulta (evita N+1 en los listados). */
    @Query("""
            select new edu.pucmm.eict.gec.repository.ConteoDetalles(
                d.prestamo.id, count(d), count(case when d.devuelto = false then 1 end))
            from PrestamoDetalle d
            where d.prestamo.id in :ids
            group by d.prestamo.id
            """)
    List<ConteoDetalles> conteosPorPrestamo(@Param("ids") Collection<Long> ids);

    /** Historial de préstamos de una unidad, con el préstamo cargado (R-46): una sola consulta. */
    @Query("""
            select d from PrestamoDetalle d
                join fetch d.prestamo
            where d.equipoSerial.id = :unidadId
            order by d.id asc
            """)
    List<PrestamoDetalle> historialPorUnidad(@Param("unidadId") Long unidadId);

    /** Detalle en el que la unidad volvió dañada o perdida: origen de su salida automática (R-32, R-64). */
    @Query("""
            select d from PrestamoDetalle d
                join fetch d.prestamo
            where d.equipoSerial.id = :unidadId
              and d.resultado in (edu.pucmm.eict.gec.domain.ResultadoDevolucion.DANADO,
                                  edu.pucmm.eict.gec.domain.ResultadoDevolucion.PERDIDO)
            order by d.id asc
            """)
    List<PrestamoDetalle> anomaliasPorUnidad(@Param("unidadId") Long unidadId);
}
