package edu.pucmm.eict.gec.security;

import java.util.Set;

import edu.pucmm.eict.gec.domain.Rol;
import edu.pucmm.eict.gec.domain.Usuario;
import edu.pucmm.eict.gec.repository.UsuarioRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * R-55: al arrancar, si no hay ningún usuario crea el administrador inicial con las variables de entorno
 * {@code GEC_ADMIN_USERNAME} / {@code GEC_ADMIN_PASSWORD}. Si faltan la contraseña y no hay usuarios,
 * el arranque falla. Si ya hay usuarios no hace nada.
 */
@Component
public class AdminInicialInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInicialInitializer.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final AdminInicialProperties propiedades;

    public AdminInicialInitializer(UsuarioRepository usuarios, PasswordEncoder passwordEncoder,
                                   AdminInicialProperties propiedades) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.propiedades = propiedades;
    }

    @Override
    public void run(ApplicationArguments args) {
        crearSiNoHayUsuarios();
    }

    /** @return true si se creó el administrador. */
    @Transactional
    public boolean crearSiNoHayUsuarios() {
        if (usuarios.count() > 0) {
            log.debug("Ya existen usuarios; no se crea el administrador inicial.");
            return false;
        }
        if (!propiedades.tienePassword()) {
            throw new IllegalStateException(
                    "No hay usuarios en la base de datos y falta la variable de entorno GEC_ADMIN_PASSWORD "
                            + "para crear el administrador inicial. Defínala (y opcionalmente GEC_ADMIN_USERNAME) y reinicie.");
        }
        String username = propiedades.usernameEfectivo();
        usuarios.save(new Usuario(username, "Administrador", null,
                passwordEncoder.encode(propiedades.password()), Set.of(Rol.ADMIN)));
        log.info("Administrador inicial '{}' creado.", username);
        return true;
    }
}
