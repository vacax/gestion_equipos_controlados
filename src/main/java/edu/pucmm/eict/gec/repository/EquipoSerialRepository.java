package edu.pucmm.eict.gec.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.EquipoSerial;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipoSerialRepository extends JpaRepository<EquipoSerial, Long> {

    /**
     * Unidades disponibles (habilitadas, BUENO, no prestadas) de un equipo, de menor a mayor id.
     * Usar {@code Pageable} para limitar la cantidad pedida.
     */
    @Query("""
            select s from EquipoSerial s
            where s.equipo.id = :equipoId
              and s.habilitado = true
              and s.estado = edu.pucmm.eict.gec.domain.EstadoEquipo.BUENO
              and s.prestado = false
            order by s.id asc
            """)
    List<EquipoSerial> disponiblesPorEquipo(@Param("equipoId") Long equipoId, Pageable limite);

    @Query("""
            select count(s) from EquipoSerial s
            where s.equipo.id = :equipoId
              and s.habilitado = true
              and s.estado = edu.pucmm.eict.gec.domain.EstadoEquipo.BUENO
              and s.prestado = false
            """)
    long contarDisponiblesPorEquipo(@Param("equipoId") Long equipoId);

    /** Todas las unidades de un equipo (incluye bajas), para el listado de unidades. */
    List<EquipoSerial> findByEquipoIdOrderByIdAsc(Long equipoId);

    /** Coincidencia exacta (la collation de la BD no distingue mayúsculas ni acentos). */
    Optional<EquipoSerial> findBySerial(String serial);

    boolean existsBySerial(String serial);

    /** Seriales que ya existen (incluidas bajas) entre los candidatos. */
    @Query("select s.serial from EquipoSerial s where s.serial in :seriales")
    List<String> serialesExistentes(@Param("seriales") Collection<String> seriales);

    List<EquipoSerial> findBySerialIn(Collection<String> seriales);

    /** Búsqueda parcial de seriales de unidades disponibles (para el selector de bajas). */
    @Query("""
            select s from EquipoSerial s join fetch s.equipo
            where s.habilitado = true and s.prestado = false
              and lower(s.serial) like lower(concat('%', :texto, '%'))
            order by s.serial asc
            """)
    List<EquipoSerial> buscarSerialesNoPrestados(@Param("texto") String texto, Pageable limite);

    /**
     * Mayor secuencia {@code n} entre los seriales generados ({@code GEC-<idEquipo>-<n>}) del equipo;
     * 0 si no hay ninguno. Incluye unidades dadas de baja.
     */
    @Query(value = """
            select coalesce(max(cast(substring_index(serial, '-', -1) as unsigned)), 0)
            from equipo_serial
            where equipo_id = :equipoId and generado = true
            """, nativeQuery = true)
    long mayorSecuenciaGenerada(@Param("equipoId") Long equipoId);

    /** true si el equipo ya tiene alguna unidad (incluidas las bajas): R-04. */
    boolean existsByEquipoId(Long equipoId);

    /** Unidades disponibles de equipos habilitados (tarjeta del dashboard). */
    @Query("""
            select count(s) from EquipoSerial s
            where s.equipo.habilitado = true
              and s.habilitado = true
              and s.estado = edu.pucmm.eict.gec.domain.EstadoEquipo.BUENO
              and s.prestado = false
            """)
    long contarDisponiblesDeEquiposHabilitados();

    /** Unidades registradas por una entrada (R-16), en el orden en que se crearon. */
    List<EquipoSerial> findByMovimientoEntradaIdOrderByIdAsc(Long movimientoId);

    /** Unidad con equipo, categoría y entrada ya cargados (R-46): una sola consulta. */
    @Query("""
            select s from EquipoSerial s
                join fetch s.equipo e
                join fetch e.categoria
                left join fetch s.movimientoEntrada
            where s.serial = :serial
            """)
    Optional<EquipoSerial> trazabilidadPorSerial(@Param("serial") String serial);

    @Query("""
            select s from EquipoSerial s
                join fetch s.equipo e
                join fetch e.categoria
                left join fetch s.movimientoEntrada
            where s.id = :id
            """)
    Optional<EquipoSerial> trazabilidadPorId(@Param("id") Long id);

    /** Seriales disponibles de un equipo con búsqueda parcial, ordenados por serial (selector del préstamo). */
    @Query("""
            select s from EquipoSerial s join fetch s.equipo
            where s.equipo.id = :equipoId
              and s.habilitado = true
              and s.estado = edu.pucmm.eict.gec.domain.EstadoEquipo.BUENO
              and s.prestado = false
              and lower(s.serial) like lower(concat('%', :texto, '%'))
            order by s.serial asc
            """)
    List<EquipoSerial> buscarDisponiblesPorEquipo(@Param("equipoId") Long equipoId, @Param("texto") String texto,
                                                 Pageable limite);
}
