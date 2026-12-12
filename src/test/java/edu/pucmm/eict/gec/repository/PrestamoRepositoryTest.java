package edu.pucmm.eict.gec.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.domain.EstadoPrestamo;
import edu.pucmm.eict.gec.domain.Prestamo;
import edu.pucmm.eict.gec.domain.PrestamoDetalle;
import edu.pucmm.eict.gec.support.AbstractIntegrationTest;
import edu.pucmm.eict.gec.support.Datos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class PrestamoRepositoryTest extends AbstractIntegrationTest {

    @Autowired Datos datos;
    @Autowired Clock clock;
    @Autowired PrestamoRepository prestamos;
    @Autowired PrestamoDetalleRepository detalles;
    @Autowired EquipoSerialRepository seriales;

    private Prestamo prestamo(String nombre, String matricula, LocalDate limite, EstadoPrestamo estado) {
        Prestamo p = new Prestamo(nombre, matricula, limite.minusDays(3), limite, null);
        p.setEstado(estado);
        return prestamos.save(p);
    }

    @Test
    void vencidosYPorVencerConFechasControladas() {
        LocalDate hoy = LocalDate.now(clock);
        assertThat(hoy).isEqualTo(LocalDate.of(2026, 3, 10));

        Prestamo antiguo = prestamo("A", "100", hoy.minusDays(5), EstadoPrestamo.PRESTADO);
        Prestamo ayer = prestamo("B", "101", hoy.minusDays(1), EstadoPrestamo.PRESTADO);
        Prestamo deHoy = prestamo("C", "102", hoy, EstadoPrestamo.PRESTADO);
        Prestamo en7 = prestamo("D", "103", hoy.plusDays(7), EstadoPrestamo.PRESTADO);
        prestamo("E", "104", hoy.plusDays(8), EstadoPrestamo.PRESTADO);
        prestamo("F", "105", hoy.minusDays(9), EstadoPrestamo.DEVUELTO);
        prestamo("G", "106", hoy.plusDays(2), EstadoPrestamo.DEVUELTO);

        assertThat(prestamos.vencidos(hoy)).extracting(Prestamo::getId)
                .containsExactly(antiguo.getId(), ayer.getId());
        assertThat(prestamos.vencidos(hoy, PageRequest.of(0, 1))).extracting(Prestamo::getId)
                .containsExactly(antiguo.getId());
        assertThat(prestamos.contarVencidos(hoy)).isEqualTo(2);

        assertThat(prestamos.porVencer(hoy, hoy.plusDays(7))).extracting(Prestamo::getId)
                .containsExactly(deHoy.getId(), en7.getId());
        assertThat(prestamos.contarPorVencer(hoy, hoy.plusDays(7))).isEqualTo(2);

        assertThat(prestamos.findByEstadoOrderByFechaLimiteAscIdAsc(EstadoPrestamo.PRESTADO)).hasSize(5);
        assertThat(prestamos.countByEstado(EstadoPrestamo.DEVUELTO)).isEqualTo(2);
    }

    @Test
    void historialPaginadoConFiltroDeTextoYEstado() {
        LocalDate hoy = LocalDate.now(clock);
        prestamo("María Pérez", "20-0001", hoy, EstadoPrestamo.PRESTADO);
        prestamo("Juan Gómez", "20-0002", hoy, EstadoPrestamo.DEVUELTO);
        prestamo("Mariano López", "21-0003", hoy, EstadoPrestamo.DEVUELTO);

        PageRequest pagina = PageRequest.of(0, 2, Sort.by("id"));
        Page<Prestamo> todos = prestamos.historial(null, null, pagina);
        assertThat(todos.getTotalElements()).isEqualTo(3);
        assertThat(todos.getContent()).hasSize(2);

        assertThat(prestamos.historial("maria", null, PageRequest.of(0, 10)).getContent())
                .extracting(Prestamo::getNombreEstudiante).containsExactlyInAnyOrder("María Pérez", "Mariano López");
        assertThat(prestamos.historial("20-0002", null, PageRequest.of(0, 10)).getContent())
                .extracting(Prestamo::getNombreEstudiante).containsExactly("Juan Gómez");
        assertThat(prestamos.historial("maria", EstadoPrestamo.DEVUELTO, PageRequest.of(0, 10)).getContent())
                .extracting(Prestamo::getNombreEstudiante).containsExactly("Mariano López");
        assertThat(prestamos.historial(null, EstadoPrestamo.PRESTADO, PageRequest.of(0, 10)).getTotalElements())
                .isEqualTo(1);
    }

    @Test
    void pendientesPorEquipoYPendientePorSerial() {
        LocalDate hoy = LocalDate.now(clock);
        CategoriaEquipo cat = datos.categoria("Laboratorio");
        Equipo osc = datos.equipo("Osciloscopio", cat, true);
        Equipo gen = datos.equipo("Generador", cat, true);
        EquipoSerial o1 = datos.unidad(osc, "O-1", EstadoEquipo.BUENO, true, true);
        EquipoSerial o2 = datos.unidad(osc, "O-2", EstadoEquipo.BUENO, true, true);
        EquipoSerial g1 = datos.unidad(gen, "G-1", EstadoEquipo.BUENO, true, true);

        Prestamo tarde = prestamo("Ana", "30-1", hoy.plusDays(5), EstadoPrestamo.PRESTADO);
        tarde.agregarDetalle(new PrestamoDetalle(o1, "admin"));
        tarde.agregarDetalle(new PrestamoDetalle(g1, "admin"));
        Prestamo pronto = prestamo("Luis", "30-2", hoy.minusDays(1), EstadoPrestamo.PRESTADO);
        PrestamoDetalle dPronto = new PrestamoDetalle(o2, "admin");
        pronto.agregarDetalle(dPronto);
        prestamos.flush();

        List<PrestamoDetalle> pendientes = detalles.pendientesPorEquipo(osc.getId());
        assertThat(pendientes).extracting(d -> d.getEquipoSerial().getSerial()).containsExactly("O-2", "O-1");
        assertThat(pendientes.get(0).getPrestamo().getNombreEstudiante()).isEqualTo("Luis");

        dPronto.setDevuelto(true);
        detalles.flush();
        assertThat(detalles.pendientesPorEquipo(osc.getId())).extracting(d -> d.getEquipoSerial().getSerial())
                .containsExactly("O-1");
        assertThat(detalles.countByPrestamoIdAndDevueltoFalse(tarde.getId())).isEqualTo(2);
        assertThat(detalles.pendientePorSerial(g1.getId())).get()
                .extracting(d -> d.getPrestamo().getId()).isEqualTo(tarde.getId());
        assertThat(detalles.pendientePorSerial(o2.getId())).isEmpty();
        assertThat(prestamos.findConDetallesById(tarde.getId())).get()
                .extracting(p -> p.getDetalles().size()).isEqualTo(2);
    }
}
