package edu.pucmm.eict.gec.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import edu.pucmm.eict.gec.domain.CategoriaEquipo;
import edu.pucmm.eict.gec.domain.Equipo;
import edu.pucmm.eict.gec.domain.EquipoSerial;
import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.support.AbstractIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class UnicidadTest extends AbstractIntegrationTest {

    @Autowired CategoriaEquipoRepository categorias;
    @Autowired EquipoRepository equipos;
    @Autowired EquipoSerialRepository seriales;
    @Autowired UsuarioRepository usuarios;

    @Test
    void equipoConElMismoNombreEnOtraCapitalizacionViolaLaRestriccion() {
        CategoriaEquipo cat = categorias.save(new CategoriaEquipo("Computación"));
        equipos.saveAndFlush(new Equipo("Laptop Dell", cat, true));

        assertThat(equipos.existsByNombreIgnoreCase("LAPTOP DELL")).isTrue();
        assertThatThrownBy(() -> equipos.saveAndFlush(new Equipo("LAPTOP dell", cat, false)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void categoriaConNombreRepetidoViolaLaRestriccion() {
        categorias.saveAndFlush(new CategoriaEquipo("Audio"));
        assertThatThrownBy(() -> categorias.saveAndFlush(new CategoriaEquipo("aUdIo")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void serialRepetidoViolaLaRestriccionAunEntreEquipos() {
        CategoriaEquipo cat = categorias.save(new CategoriaEquipo("Redes"));
        Equipo a = equipos.save(new Equipo("Switch", cat, true));
        Equipo b = equipos.save(new Equipo("Router", cat, true));
        seriales.saveAndFlush(new EquipoSerial(a, "SN-1", false));
        assertThatThrownBy(() -> seriales.saveAndFlush(new EquipoSerial(b, "sn-1", false)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void usernameRepetidoSinDistinguirMayusculasViolaLaRestriccion() {
        usuarios.saveAndFlush(new Usuario("Carlos", "Carlos", null, "x", Set.of(Rol.GESTIONAR_PRESTAMO)));
        assertThatThrownBy(() -> usuarios.saveAndFlush(new Usuario("CARLOS", "Otro", null, "x", Set.of(Rol.ADMIN))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
