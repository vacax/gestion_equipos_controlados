package edu.pucmm.eict.gec.support;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.EstadoEquipo;
import edu.pucmm.eict.gec.repository.CategoriaEquipoRepository;
import edu.pucmm.eict.gec.repository.EquipoRepository;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;

import org.springframework.stereotype.Component;

/** Siembra de datos para las pruebas de integración. */
@Component
public class Datos {

    private final CategoriaEquipoRepository categorias;
    private final EquipoRepository equipos;
    private final EquipoSerialRepository seriales;

    public Datos(CategoriaEquipoRepository categorias, EquipoRepository equipos, EquipoSerialRepository seriales) {
        this.categorias = categorias;
        this.equipos = equipos;
        this.seriales = seriales;
    }

    public CategoriaEquipo categoria(String nombre) {
        return categorias.save(new CategoriaEquipo(nombre));
    }

    public CategoriaEquipo categoriaGuardar(CategoriaEquipo categoria) {
        return categorias.save(categoria);
    }

    public Equipo equipo(String nombre, CategoriaEquipo categoria, boolean requiereSerial) {
        return equipos.save(new Equipo(nombre, categoria, requiereSerial));
    }

    public Equipo equipoGuardar(Equipo equipo) {
        return equipos.save(equipo);
    }

    public EquipoSerial unidad(Equipo equipo, String serial, EstadoEquipo estado, boolean prestado, boolean habilitado) {
        return unidad(equipo, serial, false, estado, prestado, habilitado);
    }

    public EquipoSerial unidad(Equipo equipo, String serial, boolean generado, EstadoEquipo estado,
                               boolean prestado, boolean habilitado) {
        EquipoSerial u = new EquipoSerial(equipo, serial, generado);
        u.setEstado(estado);
        u.setPrestado(prestado);
        u.setHabilitado(habilitado);
        return seriales.save(u);
    }
}
