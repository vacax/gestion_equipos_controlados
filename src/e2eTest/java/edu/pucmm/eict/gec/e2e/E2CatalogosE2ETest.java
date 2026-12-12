package edu.pucmm.eict.gec.e2e;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.pucmm.eict.gec.e2e.Vaadin.Fila;
import edu.pucmm.eict.gec.e2e.paginas.CategoriasPage;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage;

import static org.assertj.core.api.Assertions.assertThat;

class E2CatalogosE2ETest extends E2EBase {

    @Test
    @DisplayName("E2: crear categoría y dos equipos (con y sin serial) los muestra en el grid con total 0")
    void categoriaYEquiposAparecenConTotalCero() {
        entrarComoAdmin();
        String categoria = datos.nombre("Computacion");
        String conSerial = datos.nombre("Laptop");
        String sinSerial = datos.nombre("Proyector");

        CategoriasPage categorias = new CategoriasPage(page).abrir();
        categorias.crear(categoria);
        assertThat(categorias.listada(categoria)).isTrue();

        EquiposPage equipos = new EquiposPage(page).abrir();
        equipos.crear(conSerial, categoria, true);
        equipos.crear(sinSerial, categoria, false);

        // Columnas: Nombre, Categoría, Requiere serial, Total, Disponible, Prestado, Estado
        List<String> laptop = equipos.fila(conSerial).celdas();
        assertThat(laptop.subList(0, 6)).containsExactly(conSerial, categoria, "Sí", "0", "0", "0");
        assertThat(laptop.get(6)).isEqualTo("Habilitado");
        List<String> proyector = equipos.fila(sinSerial).celdas();
        assertThat(proyector.subList(0, 6)).containsExactly(sinSerial, categoria, "No", "0", "0", "0");
        assertThat(equipos.seriales(conSerial, 0)).isEmpty();
    }

    @Test
    @DisplayName("E2: un equipo con el nombre repetido (otra capitalización) se rechaza y no se crea")
    void nombreDeEquipoDuplicadoSeRechaza() {
        entrarComoAdmin();
        String categoria = new Fixture(page, datos).categoria();
        String nombre = datos.nombre("Camara");
        EquiposPage equipos = new EquiposPage(page).abrir();
        equipos.crear(nombre, categoria, false);

        String mensaje = equipos.intentarCrearDuplicado(nombre.toUpperCase(), categoria);

        assertThat(mensaje).isEqualTo("Ya existe un equipo con ese nombre");
        List<Fila> existentes = equipos.filasQueContienen(datos.sufijo());
        assertThat(existentes).hasSize(1);
        assertThat(existentes.get(0).celdas().get(0)).isEqualTo(nombre);
    }
}
