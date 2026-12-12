package edu.pucmm.eict.gec.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.Prestamo;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrestamoRepository extends JpaRepository<Prestamo, Long> {

    List<Prestamo> findByEstadoOrderByFechaLimiteAscIdAsc(EstadoPrestamo estado);

    long countByEstado(EstadoPrestamo estado);

    @EntityGraph(attributePaths = {"detalles", "detalles.equipoSerial", "detalles.equipoSerial.equipo"})
    Optional<Prestamo> findConDetallesById(Long id);

    /** Activos con {@code fechaLimite < hoy}, más atrasados primero. Pageable para el "top 5". */
    @Query("""
            select p from Prestamo p
            where p.estado = edu.pucmm.eict.gec.domain.EstadoPrestamo.PRESTADO and p.fechaLimite < :hoy
            order by p.fechaLimite asc, p.id asc
            """)
    List<Prestamo> vencidos(@Param("hoy") LocalDate hoy, Pageable limite);

    @Query("""
            select p from Prestamo p
            where p.estado = edu.pucmm.eict.gec.domain.EstadoPrestamo.PRESTADO and p.fechaLimite < :hoy
            order by p.fechaLimite asc, p.id asc
            """)
    List<Prestamo> vencidos(@Param("hoy") LocalDate hoy);

    @Query("""
            select count(p) from Prestamo p
            where p.estado = edu.pucmm.eict.gec.domain.EstadoPrestamo.PRESTADO and p.fechaLimite < :hoy
            """)
    long contarVencidos(@Param("hoy") LocalDate hoy);

    /** Activos con {@code hoy <= fechaLimite <= hasta} (R-42). */
    @Query("""
            select p from Prestamo p
            where p.estado = edu.pucmm.eict.gec.domain.EstadoPrestamo.PRESTADO
              and p.fechaLimite >= :hoy and p.fechaLimite <= :hasta
            order by p.fechaLimite asc, p.id asc
            """)
    List<Prestamo> porVencer(@Param("hoy") LocalDate hoy, @Param("hasta") LocalDate hasta);

    @Query("""
            select count(p) from Prestamo p
            where p.estado = edu.pucmm.eict.gec.domain.EstadoPrestamo.PRESTADO
              and p.fechaLimite >= :hoy and p.fechaLimite <= :hasta
            """)
    long contarPorVencer(@Param("hoy") LocalDate hoy, @Param("hasta") LocalDate hasta);

    /** Historial paginado; {@code texto} (nombre o matrícula) y {@code estado} son opcionales (null = sin filtro). */
    @Query("""
            select p from Prestamo p
            where (:estado is null or p.estado = :estado)
              and (:texto is null
                   or lower(p.nombreEstudiante) like lower(concat('%', :texto, '%'))
                   or lower(p.matriculaEstudiante) like lower(concat('%', :texto, '%')))
            """)
    Page<Prestamo> historial(@Param("texto") String texto, @Param("estado") EstadoPrestamo estado, Pageable pageable);

    /**
     * Carga el préstamo incrementando su versión al confirmar: serializa las recepciones simultáneas
     * del mismo préstamo (si no, dos recepciones de detalles distintos podrían dejarlo en PRESTADO con todo devuelto).
     */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select p from Prestamo p where p.id = :id")
    Optional<Prestamo> findParaActualizar(@Param("id") Long id);
}
