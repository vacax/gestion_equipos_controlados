package edu.pucmm.eict.gec.service;

import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.repository.CategoriaEquipoRepository;
import edu.pucmm.eict.gec.repository.EquipoRepository;
import edu.pucmm.eict.gec.repository.EquipoResumen;
import edu.pucmm.eict.gec.repository.EquipoSerialRepository;
import edu.pucmm.eict.gec.service.dto.UnidadDto;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Equipos (R-02, R-03, R-04). Roles: gestionar equipos; {@link #listarHabilitados()} es el selector
 * que también usan Movimientos y Préstamos.
 */
@Service
@RolesAllowed({"ADMIN", "GESTIONAR_EQUIPO"})
public class EquipoService {

    private final EquipoRepository equipos;
    private final CategoriaEquipoRepository categorias;
    private final EquipoSerialRepository seriales;

    public EquipoService(EquipoRepository equipos, CategoriaEquipoRepository categorias,
                         EquipoSerialRepository seriales) {
        this.equipos = equipos;
        this.categorias = categorias;
        this.seriales = seriales;
    }

    /** Listado con total/disponible/prestado (una sola consulta). {@code texto} filtra por equipo o categoría. */
    @Transactional(readOnly = true)
    public List<EquipoResumen> listar(String texto) {
        String filtro = Textos.normalizar(texto);
        List<EquipoResumen> todos = equipos.resumenes();
        if (filtro == null) {
            return todos;
        }
        String clave = Textos.clave(filtro);
        return todos.stream()
                .filter(e -> Textos.clave(e.nombre()).contains(clave)
                        || Textos.clave(e.categoriaNombre()).contains(clave))
                .toList();
    }

    /** Equipos habilitados (R-03) con sus cantidades; selector de entradas, bajas y préstamos. */
    @RolesAllowed({"ADMIN", "GESTIONAR_EQUIPO", "GESTIONAR_MOVIMIENTO", "GESTIONAR_PRESTAMO"})
    @Transactional(readOnly = true)
    public List<EquipoResumen> listarHabilitados() {
        return equipos.resumenes().stream().filter(EquipoResumen::habilitado).toList();
    }

    @Transactional(readOnly = true)
    public EquipoResumen obtener(Long id) {
        return equipos.resumen(id).orElseThrow(() -> new ReglaNegocioException("El equipo no existe"));
    }

    /** Todas las unidades del equipo, incluidas las bajas, de menor a mayor id. */
    @Transactional(readOnly = true)
    public List<UnidadDto> unidades(Long equipoId) {
        if (!equipos.existsById(equipoId)) {
            throw new ReglaNegocioException("El equipo no existe");
        }
        return seriales.findByEquipoIdOrderByIdAsc(equipoId).stream().map(UnidadDto::de).toList();
    }

    @Transactional(readOnly = true)
    public boolean nombreDisponible(String nombre, Long idActual) {
        String limpio = Textos.normalizar(nombre);
        if (limpio == null) {
            return false;
        }
        return idActual == null
                ? !equipos.existsByNombreIgnoreCase(limpio)
                : !equipos.existsByNombreIgnoreCaseAndIdNot(limpio, idActual);
    }

    @Transactional
    public EquipoResumen guardar(GuardarEquipoCmd cmd) {
        cmd.validar();
        if (!nombreDisponible(cmd.nombre(), cmd.id())) {
            throw new ReglaNegocioException("Ya existe un equipo con el nombre \"" + cmd.nombre() + "\"");
        }
        CategoriaEquipo categoria = categorias.findById(cmd.categoriaId())
                .orElseThrow(() -> new ReglaNegocioException("La categoría seleccionada no existe"));
        Equipo equipo;
        if (cmd.id() == null) {
            exigirCategoriaHabilitada(categoria);
            equipo = new Equipo(cmd.nombre(), categoria, cmd.requiereSerial());
        } else {
            equipo = equipos.findById(cmd.id()).orElseThrow(() -> new ReglaNegocioException("El equipo no existe"));
            if (equipo.isRequiereSerial() != cmd.requiereSerial() && seriales.existsByEquipoId(equipo.getId())) {
                throw new ReglaNegocioException(
                        "No se puede cambiar si requiere serial: el equipo ya tiene unidades registradas");
            }
            // Si conserva su categoría (aunque luego la hayan deshabilitado) se permite editar el resto.
            if (!equipo.getCategoria().getId().equals(categoria.getId())) {
                exigirCategoriaHabilitada(categoria);
            }
            equipo.setNombre(cmd.nombre());
            equipo.setCategoria(categoria);
            equipo.setRequiereSerial(cmd.requiereSerial());
        }
        equipo.setHabilitado(cmd.habilitado());
        Equipo guardado = equipo;
        TraduccionErrores.volcar(() -> equipos.saveAndFlush(guardado),
                "El equipo fue modificado por otro usuario, intente de nuevo",
                "Ya existe un equipo con el nombre \"" + cmd.nombre() + "\"");
        return obtener(guardado.getId());
    }

    private static void exigirCategoriaHabilitada(CategoriaEquipo categoria) {
        if (!categoria.isHabilitado()) {
            throw new ReglaNegocioException("La categoría \"" + categoria.getNombre() + "\" está deshabilitada");
        }
    }
}
