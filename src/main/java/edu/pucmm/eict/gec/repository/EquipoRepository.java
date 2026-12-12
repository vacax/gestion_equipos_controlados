package edu.pucmm.eict.gec.repository;

import java.util.List;
import java.util.Optional;

import edu.pucmm.eict.gec.domain.Equipo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipoRepository extends JpaRepository<Equipo, Long> {

    String RESUMEN_SELECT = """
            select new edu.pucmm.eict.gec.repository.EquipoResumen(
                e.id, e.nombre, c.id, c.nombre, e.requiereSerial, e.habilitado,
                count(case when s.habilitado = true then 1 end),
                count(case when s.habilitado = true
                            and s.estado = edu.pucmm.eict.gec.domain.EstadoEquipo.BUENO
                            and s.prestado = false then 1 end),
                count(case when s.prestado = true then 1 end))
            from Equipo e
                join e.categoria c
                left join EquipoSerial s on s.equipo = e
            """;

    String RESUMEN_GROUP = """
            group by e.id, e.nombre, c.id, c.nombre, e.requiereSerial, e.habilitado
            """;

    /** Listado de equipos con total / disponible / prestado en UNA consulta. */
    @Query(RESUMEN_SELECT + RESUMEN_GROUP + " order by e.nombre")
    List<EquipoResumen> resumenes();

    @Query(RESUMEN_SELECT + " where e.id = :id " + RESUMEN_GROUP)
    Optional<EquipoResumen> resumen(@Param("id") Long id);

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    List<Equipo> findByHabilitadoTrueOrderByNombreAsc();

    long countByHabilitadoTrue();
}
