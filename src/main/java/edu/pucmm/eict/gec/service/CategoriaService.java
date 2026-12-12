package edu.pucmm.eict.gec.service;

import java.util.List;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.repository.CategoriaEquipoRepository;
import edu.pucmm.eict.gec.service.dto.CategoriaDto;

import jakarta.annotation.security.RolesAllowed;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Categorías de equipos (R-01, R-03). Roles: gestionar categorías; el listado de habilitadas
 * (selector del formulario de equipos) también lo puede usar quien gestiona equipos.
 */
@Service
@RolesAllowed({"ADMIN", "GESTIONAR_CATEGORIA_EQUIPO"})
public class CategoriaService {

    private final CategoriaEquipoRepository categorias;

    public CategoriaService(CategoriaEquipoRepository categorias) {
        this.categorias = categorias;
    }

    @Transactional(readOnly = true)
    public List<CategoriaDto> listar() {
        return categorias.findAllByOrderByNombreAsc().stream().map(CategoriaDto::de).toList();
    }

    /** Solo las habilitadas (R-03): selector de alta de equipos. */
    @RolesAllowed({"ADMIN", "GESTIONAR_CATEGORIA_EQUIPO", "GESTIONAR_EQUIPO"})
    @Transactional(readOnly = true)
    public List<CategoriaDto> listarHabilitadas() {
        return categorias.findByHabilitadoTrueOrderByNombreAsc().stream().map(CategoriaDto::de).toList();
    }

    @Transactional(readOnly = true)
    public CategoriaDto obtener(Long id) {
        return CategoriaDto.de(buscar(id));
    }

    /** Para validadores del formulario: true si el nombre no lo usa otra categoría (idActual puede ser null). */
    @Transactional(readOnly = true)
    public boolean nombreDisponible(String nombre, Long idActual) {
        String limpio = Textos.normalizar(nombre);
        if (limpio == null) {
            return false;
        }
        return idActual == null
                ? !categorias.existsByNombreIgnoreCase(limpio)
                : !categorias.existsByNombreIgnoreCaseAndIdNot(limpio, idActual);
    }

    @Transactional
    public CategoriaDto guardar(GuardarCategoriaCmd cmd) {
        cmd.validar();
        if (!nombreDisponible(cmd.nombre(), cmd.id())) {
            throw new ReglaNegocioException("Ya existe una categoría con el nombre \"" + cmd.nombre() + "\"");
        }
        CategoriaEquipo categoria = cmd.id() == null ? new CategoriaEquipo(cmd.nombre()) : buscar(cmd.id());
        categoria.setNombre(cmd.nombre());
        categoria.setHabilitado(cmd.habilitado());
        TraduccionErrores.volcar(() -> categorias.saveAndFlush(categoria),
                "La categoría fue modificada por otro usuario, intente de nuevo",
                "Ya existe una categoría con el nombre \"" + cmd.nombre() + "\"");
        return CategoriaDto.de(categoria);
    }

    private CategoriaEquipo buscar(Long id) {
        return categorias.findById(id).orElseThrow(() -> new ReglaNegocioException("La categoría no existe"));
    }
}
