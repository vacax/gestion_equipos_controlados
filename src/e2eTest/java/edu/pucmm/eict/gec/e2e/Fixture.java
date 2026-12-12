package edu.pucmm.eict.gec.e2e;

import java.util.List;
import java.util.stream.IntStream;

import com.microsoft.playwright.Page;

import edu.pucmm.eict.gec.e2e.paginas.CategoriasPage;
import edu.pucmm.eict.gec.e2e.paginas.EquiposPage;
import edu.pucmm.eict.gec.e2e.paginas.MovimientosPage;

/**
 * Prepara, por la propia interfaz y con nombres únicos de la prueba, las categorías y el inventario que
 * necesita cada escenario. Requiere una sesión con permisos de administrador ya abierta en la página.
 */
public final class Fixture {

    private final Datos datos;
    private final CategoriasPage categorias;
    private final EquiposPage equipos;
    private final MovimientosPage movimientos;

    public Fixture(Page page, Datos datos) {
        this.datos = datos;
        this.categorias = new CategoriasPage(page);
        this.equipos = new EquiposPage(page);
        this.movimientos = new MovimientosPage(page);
    }

    /** Crea una categoría única y devuelve su nombre. */
    public String categoria() {
        String nombre = datos.nombre("Categoria");
        categorias.abrir().crear(nombre);
        return nombre;
    }

    /** Crea un equipo sin serial con {@code stock} unidades en inventario; devuelve su nombre. */
    public String equipoSinSerial(String categoria, String base, int stock) {
        String nombre = datos.nombre(base);
        equipos.abrir().crear(nombre, categoria, false);
        if (stock > 0) {
            movimientos.abrir().entradaSinSerial(nombre, stock, "Stock inicial " + datos.sufijo());
        }
        return nombre;
    }

    /** Crea un equipo con serial y registra una entrada con {@code cantidad} seriales de fabricante. */
    public ConSeriales equipoConSeriales(String categoria, String base, int cantidad) {
        String nombre = datos.nombre(base);
        equipos.abrir().crear(nombre, categoria, true);
        List<String> seriales = IntStream.rangeClosed(1, cantidad).mapToObj(i -> datos.serial("SN-" + base.toUpperCase().replace(" ", ""), i)).toList();
        movimientos.abrir().entradaConSeriales(nombre, seriales, "Lote inicial " + datos.sufijo());
        return new ConSeriales(nombre, seriales);
    }

    public record ConSeriales(String nombre, List<String> seriales) {
    }
}
