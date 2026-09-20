package bo.edu.ucb.saducb.modules.seguridad.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Unitario puro (Mockito, sin contexto de Spring) — a propósito, no un {@code @SpringBootTest} más:
 * el caso "la aplicación no arranca sin config ni ADMINISTRADOR activo" tira una excepción desde
 * {@code run()} que, en un contexto real, abortaría el arranque del contexto compartido que usan
 * las otras ~160 pruebas de integración de este proyecto. Probarlo así evita ese choque y además es
 * la forma correcta de probar la lógica de decisión en sí, aislada de Spring.
 */
@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

	private static final String NOMBRE = "Administrador de Prueba";
	private static final String EMAIL = "admin-rescate@ucb.edu.bo";
	private static final String PASSWORD = "clave12345";

	@Mock
	private UsuarioRepository usuarioRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	private AdminBootstrapRunner runner(String email, String password) {
		return new AdminBootstrapRunner(usuarioRepository, passwordEncoder, NOMBRE, email, password);
	}

	// Si ya hay un ADMINISTRADOR activo, el runner no toca nada — ni siquiera busca por email —, con o
	// sin configuración de rescate presente. No es un reset de contraseña en cada arranque.
	@Test
	void noHaceNadaSiYaHayUnAdministradorActivo() {
		when(usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)).thenReturn(true);

		runner(EMAIL, PASSWORD).run();

		verify(usuarioRepository, never()).findByEmail(any());
		verify(usuarioRepository, never()).save(any());
	}

	// El caso de rescate real: la cuenta con ese email existe pero está desactivada (o degradada) —
	// se reactiva, se fuerza el rol ADMINISTRADOR y se re-hashea la contraseña configurada, en vez de
	// intentar insertar una fila nueva con el mismo email (que reventaría por el unique constraint).
	@Test
	void reactivaLaCuentaDesactivadaConEseEmailEnVezDeCrearUnaNueva() {
		when(usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)).thenReturn(false);
		Usuario existente = new Usuario();
		existente.setNombre("Nombre viejo");
		existente.setEmail(EMAIL);
		existente.setRolSistema(RolSistema.ADMINISTRADOR);
		existente.setActivo(false);
		when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existente));
		when(passwordEncoder.encode(PASSWORD)).thenReturn("hash-nuevo");

		runner(EMAIL, PASSWORD).run();

		assertThat(existente.isActivo()).isTrue();
		assertThat(existente.getRolSistema()).isEqualTo(RolSistema.ADMINISTRADOR);
		assertThat(existente.getPasswordHash()).isEqualTo("hash-nuevo");
		verify(usuarioRepository).save(existente);
	}

	// Promueve una cuenta que existe, está activa, pero quedó como USUARIO (degradada) — no solo el
	// caso "desactivada".
	@Test
	void promueveUnaCuentaActivaQueQuedoComoUsuario() {
		when(usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)).thenReturn(false);
		Usuario existente = new Usuario();
		existente.setNombre("Alguien");
		existente.setEmail(EMAIL);
		existente.setRolSistema(RolSistema.USUARIO);
		existente.setActivo(true);
		when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existente));
		when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");

		runner(EMAIL, PASSWORD).run();

		assertThat(existente.getRolSistema()).isEqualTo(RolSistema.ADMINISTRADOR);
		assertThat(existente.isActivo()).isTrue();
		verify(usuarioRepository).save(existente);
	}

	// Sin ADMINISTRADOR activo y sin ninguna cuenta con ese email todavía: se crea una nueva.
	@Test
	void creaUnaCuentaNuevaSiNoExisteNingunaConEseEmail() {
		when(usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)).thenReturn(false);
		when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
		when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");

		runner(EMAIL, PASSWORD).run();

		verify(usuarioRepository)
				.save(org.mockito.ArgumentMatchers.argThat(u -> u.getEmail().equals(EMAIL)
						&& u.getNombre().equals(NOMBRE)
						&& u.getRolSistema() == RolSistema.ADMINISTRADOR
						&& u.isActivo()
						&& u.getPasswordHash().equals("hash")));
	}

	// BOOTSTRAP_ADMIN_EMAIL configurado con mayúsculas o espacios encuentra la cuenta guardada en minúsculas, en vez
	// de intentar crear otra que chocaría con el índice único.
	@Test
	void buscaLaCuentaConElEmailDeLaConfiguracionNormalizado() {
		when(usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)).thenReturn(false);
		Usuario existente = new Usuario();
		existente.setEmail(EMAIL);
		existente.setRolSistema(RolSistema.USUARIO);
		when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existente));
		when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");

		runner(" " + EMAIL.toUpperCase() + " ", PASSWORD).run();

		assertThat(existente.getRolSistema()).isEqualTo(RolSistema.ADMINISTRADOR);
		verify(usuarioRepository).save(existente);
	}

	// El caso "fallar rápido y ruidosamente": sin ADMINISTRADOR activo y sin configuración de rescate
	// (email/password vacíos), la aplicación no debe arrancar — el mensaje tiene que decir qué
	// variables faltan, para que quien despliega sepa exactamente qué configurar.
	@Test
	void noArrancaSiNoHayAdministradorActivoYFaltaConfiguracion() {
		when(usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)).thenReturn(false);

		assertThatThrownBy(() -> runner("", "").run())
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("BOOTSTRAP_ADMIN_EMAIL")
				.hasMessageContaining("BOOTSTRAP_ADMIN_PASSWORD");

		verify(usuarioRepository, never()).save(any());
	}

	// Si falta configuración pero SÍ hay un ADMINISTRADOR activo, no hay nada que rescatar — no debe
	// fallar el arranque.
	@Test
	void noFallaPorFaltaDeConfiguracionSiYaHayAdministradorActivo() {
		when(usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)).thenReturn(true);

		runner("", "").run();

		verify(usuarioRepository, never()).save(any());
	}
}
