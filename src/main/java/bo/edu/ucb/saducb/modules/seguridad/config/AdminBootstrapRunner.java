package bo.edu.ucb.saducb.modules.seguridad.config;

import bo.edu.ucb.saducb.common.Emails;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Mecanismo de "break-glass", no solo sembrado de dev. Si el sistema se queda sin ningún
 * ADMINISTRADOR activo (una cuenta borrada lógicamente, degradada o con la contraseña perdida, o un
 * dump restaurado y editado a mano por fuera de la API) no hay forma de recuperar la administración
 * sin este runner: la API ya no deja entrar a nadie con permiso para arreglarlo.
 *
 * <p>Es el <b>último</b> recurso, no el plan de continuidad: exige configurar variables de entorno y
 * reiniciar el servidor, que en un despliegue gestionado significa un redeploy. Por eso conviene que
 * haya <b>más de un</b> ADMINISTRADOR activo (ver {@code AutoBloqueoAdministradorException}).
 *
 * <p>Deliberadamente sin {@code @Profile}: en producción actúa solo si se configuraron las
 * variables de rescate ({@code BOOTSTRAP_ADMIN_EMAIL}/{@code BOOTSTRAP_ADMIN_PASSWORD}, sin default
 * fuera de {@code application-dev.yaml}) y no existe ya un ADMINISTRADOR activo. Si no hay ADMINISTRADOR
 * activo y tampoco hay configuración de rescate, la aplicación falla al arrancar a propósito — un
 * despliegue que no levanta es preferible a uno que levanta y nadie puede administrar.
 */
@Component
public class AdminBootstrapRunner implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final String nombre;
	private final String email;
	private final String password;

	public AdminBootstrapRunner(
			UsuarioRepository usuarioRepository,
			PasswordEncoder passwordEncoder,
			@Value("${sad-ucb.bootstrap-admin.nombre}") String nombre,
			@Value("${sad-ucb.bootstrap-admin.email}") String email,
			@Value("${sad-ucb.bootstrap-admin.password}") String password) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.nombre = nombre;
		// Normalizado para que BOOTSTRAP_ADMIN_EMAIL encuentre la cuenta aunque se configure con otra capitalización.
		this.email = Emails.normalizar(email);
		this.password = password;
	}

	@Override
	public void run(String... args) {
		boolean hayAdministradorActivo = usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR);
		boolean hayConfigDeRescate = !esVacia(email) && !esVacia(password);

		if (!hayConfigDeRescate) {
			if (hayAdministradorActivo) {
				return; // sistema operable, no hace falta rescate
			}
			throw new IllegalStateException(mensajeSinAdminYSinConfig());
		}

		if (hayAdministradorActivo) {
			// Hay configuración de rescate presente pero el sistema ya es operable — no se toca nada:
			// esto es un break-glass, no un reset de contraseña en cada arranque.
			return;
		}

		// Nunca insertar a ciegas: usuario.email es unique, y si la cuenta ya existe (desactivada o
		// degradada) un save de una fila nueva con el mismo email revienta el arranque con una
		// violación de constraint. Hay que buscar primero y reactivar, no crear.
		Optional<Usuario> existente = usuarioRepository.findByEmail(email);
		if (existente.isPresent()) {
			Usuario admin = existente.get();
			admin.setActivo(true);
			admin.setRolSistema(RolSistema.ADMINISTRADOR);
			admin.setPasswordHash(passwordEncoder.encode(password));
			// Si esa cuenta venía de un restablecimiento hecho por otro administrador, la marca de
			// contraseña temporal seguiría puesta y el rescate entraría a chocar contra el candado —
			// justo cuando ya no queda nadie que pueda destrabarlo. La contraseña de acá la puso quien
			// controla las variables de entorno del servidor, no hay un tercero que la conozca.
			admin.setPasswordTemporal(false);
			usuarioRepository.save(admin);
			log.warn("ADMINISTRADOR reactivado por bootstrap de rescate: {}", email);
		} else {
			Usuario admin = new Usuario();
			admin.setNombre(nombre);
			admin.setEmail(email);
			admin.setPasswordHash(passwordEncoder.encode(password));
			admin.setRolSistema(RolSistema.ADMINISTRADOR);
			admin.setActivo(true);
			usuarioRepository.save(admin);
			log.warn("ADMINISTRADOR creado por bootstrap de rescate: {}", email);
		}
	}

	private boolean esVacia(String valor) {
		return valor == null || valor.isBlank();
	}

	private String mensajeSinAdminYSinConfig() {
		List<String> faltantes = new ArrayList<>();
		if (esVacia(email)) {
			faltantes.add("BOOTSTRAP_ADMIN_EMAIL");
		}
		if (esVacia(password)) {
			faltantes.add("BOOTSTRAP_ADMIN_PASSWORD");
		}
		return "No existe ningún ADMINISTRADOR activo y falta configuración de rescate (" + String.join(", ", faltantes)
				+ ") para crear uno. Configurá esas variables de entorno y reiniciá — sin un ADMINISTRADOR activo, "
				+ "nadie puede administrar el sistema.";
	}
}
