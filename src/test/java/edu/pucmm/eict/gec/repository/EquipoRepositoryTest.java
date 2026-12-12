package edu.pucmm.eict.gec.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.support.AbstractIntegrationTest;
import edu.pucmm.eict.gec.support.Datos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class EquipoRepositoryTest extends AbstractIntegrationTest {

    @Autowired Datos datos;
    @Autowired EquipoRepository equipos;
    @Autowired EquipoSerialRepository seriales;

    @Test
    void resumenCuentaTotalDisponibleYPrestadoFiltrandoUnidadesNoValidas() {
        CategoriaEquipo cat = datos.categoria("Computación");
        Equipo laptop = datos.equipo("Laptop", cat, true);
        datos.unidad(laptop, "L-1", EstadoEquipo.BUENO, false, true);   // disponible
        datos.unidad(laptop, "L-2", EstadoEquipo.BUENO, false, true);   // disponible
        datos.unidad(laptop, "L-3", EstadoEquipo.BUENO, true, true);    // prestada
        datos.unidad(laptop, "L-4", EstadoEquipo.DANADO, false, true);  // cuenta en total, no disponible
        datos.unidad(laptop, "L-5", EstadoEquipo.DANADO, false, false); // baja
        datos.unidad(laptop, "L-6", EstadoEquipo.BUENO, false, false);  // baja
        datos.unidad(laptop, "L-7", EstadoEquipo.PERDIDO, false, false); // baja

        Equipo mouse = datos.equipo("Mouse", cat, false);
        datos.unidad(mouse, "GEC-9-0001", true, EstadoEquipo.BUENO, false, true);
        Equipo vacio = datos.equipo("Cable", cat, false);

        List<EquipoResumen> lista = equipos.resumenes();

        EquipoResumen rLaptop = lista.stream().filter(r -> r.id().equals(laptop.getId())).findFirst().orElseThrow();
        assertThat(rLaptop.total()).isEqualTo(4);
        assertThat(rLaptop.disponible()).isEqualTo(2);
        assertThat(rLaptop.prestado()).isEqualTo(1);
        assertThat(rLaptop.nombre()).isEqualTo("Laptop");
        assertThat(rLaptop.categoriaNombre()).isEqualTo("Computación");
        assertThat(rLaptop.requiereSerial()).isTrue();

        EquipoResumen rMouse = lista.stream().filter(r -> r.id().equals(mouse.getId())).findFirst().orElseThrow();
        assertThat(rMouse.total()).isEqualTo(1);
        assertThat(rMouse.disponible()).isEqualTo(1);
        assertThat(rMouse.prestado()).isZero();

        EquipoResumen rVacio = lista.stream().filter(r -> r.id().equals(vacio.getId())).findFirst().orElseThrow();
        assertThat(rVacio.total()).isZero();
        assertThat(rVacio.disponible()).isZero();
        assertThat(rVacio.prestado()).isZero();

        assertThat(equipos.resumen(laptop.getId())).get().isEqualTo(rLaptop);
        assertThat(equipos.resumen(-1L)).isEmpty();
        // ordenado por nombre
        assertThat(lista).extracting(EquipoResumen::nombre).isSorted();
    }

    @Test
    void unidadesPrestadasPeroDeshabilitadasSiguenContandoComoPrestadas() {
        CategoriaEquipo cat = datos.categoria("Audio");
        Equipo e = datos.equipo("Micrófono", cat, true);
        datos.unidad(e, "M-1", EstadoEquipo.BUENO, true, true);
        EquipoResumen r = equipos.resumen(e.getId()).orElseThrow();
        assertThat(r.total()).isEqualTo(1);
        assertThat(r.disponible()).isZero();
        assertThat(r.prestado()).isEqualTo(1);
    }

    @Test
    void disponiblesPorEquipoVienenOrdenadasPorIdYSoloValidas() {
        CategoriaEquipo cat = datos.categoria("Redes");
        Equipo router = datos.equipo("Router", cat, true);
        EquipoSerial a = datos.unidad(router, "R-A", EstadoEquipo.BUENO, false, true);
        datos.unidad(router, "R-B", EstadoEquipo.BUENO, true, true);
        datos.unidad(router, "R-C", EstadoEquipo.DANADO, false, true);
        datos.unidad(router, "R-D", EstadoEquipo.BUENO, false, false);
        EquipoSerial e = datos.unidad(router, "R-E", EstadoEquipo.BUENO, false, true);
        EquipoSerial f = datos.unidad(router, "R-F", EstadoEquipo.BUENO, false, true);

        assertThat(seriales.disponiblesPorEquipo(router.getId(), PageRequest.of(0, 10)))
                .extracting(EquipoSerial::getId).containsExactly(a.getId(), e.getId(), f.getId());
        assertThat(seriales.disponiblesPorEquipo(router.getId(), PageRequest.of(0, 2)))
                .extracting(EquipoSerial::getId).containsExactly(a.getId(), e.getId());
        assertThat(seriales.contarDisponiblesPorEquipo(router.getId())).isEqualTo(3);
    }

    @Test
    void mayorSecuenciaGeneradaIncluyeBajasYIgnoraSerialesManuales() {
        CategoriaEquipo cat = datos.categoria("Varios");
        Equipo e = datos.equipo("Cargador", cat, false);
        assertThat(seriales.mayorSecuenciaGenerada(e.getId())).isZero();

        datos.unidad(e, "GEC-" + e.getId() + "-0003", true, EstadoEquipo.BUENO, false, true);
        datos.unidad(e, "GEC-" + e.getId() + "-0011", true, EstadoEquipo.PERDIDO, false, false);
        datos.unidad(e, "GEC-" + e.getId() + "-0007", true, EstadoEquipo.BUENO, false, true);
        datos.unidad(e, "MANUAL-99999", false, EstadoEquipo.BUENO, false, true);

        assertThat(seriales.mayorSecuenciaGenerada(e.getId())).isEqualTo(11);
    }

    @Test
    void busquedaDeSerial() {
        CategoriaEquipo cat = datos.categoria("Cámaras");
        Equipo e = datos.equipo("Cámara", cat, true);
        EquipoSerial u1 = datos.unidad(e, "CAM-ABC-1", EstadoEquipo.BUENO, false, true);
        datos.unidad(e, "CAM-ABC-2", EstadoEquipo.BUENO, true, true);
        datos.unidad(e, "CAM-ABC-3", EstadoEquipo.BUENO, false, false);

        assertThat(seriales.findBySerial("cam-abc-1")).get().extracting(EquipoSerial::getId).isEqualTo(u1.getId());
        assertThat(seriales.existsBySerial("CAM-ABC-3")).isTrue();
        assertThat(seriales.serialesExistentes(List.of("CAM-ABC-1", "NO-EXISTE"))).containsExactly("CAM-ABC-1");
        assertThat(seriales.buscarSerialesNoPrestados("abc", PageRequest.of(0, 10)))
                .extracting(EquipoSerial::getSerial).containsExactly("CAM-ABC-1");
        assertThat(seriales.findByEquipoIdOrderByIdAsc(e.getId())).hasSize(3);
    }
}
