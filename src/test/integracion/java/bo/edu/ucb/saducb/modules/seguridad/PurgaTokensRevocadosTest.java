package bo.edu.ucb.saducb.modules.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.TokenRevocado;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.TokenRevocadoRepository;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.modules.seguridad.service.PurgaTokensRevocados;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * La purga se invoca a mano en vez de esperar al cron: lo que importa es <b>a qué filas alcanza</b>,
 * no a qué hora corre.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PurgaTokensRevocadosTest {

	@Autowired
	private PurgaTokensRevocados purga;

	@Autowired
	private TokenRevocadoRepository tokenRevocadoRepository;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Long crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Purga");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode("clave12345"));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario).getId();
	}

	private String revocar(Long usuarioId, OffsetDateTime expiraEn) {
		String jti = UUID.randomUUID().toString();
		tokenRevocadoRepository.save(new TokenRevocado(usuarioId, jti, expiraEn));
		return jti;
	}

	/**
	 * Las dos mitades del mismo test, juntas a propósito: que borre lo vencido no sirve de nada si de
	 * paso se lleva una revocación vigente — eso le devolvería validez a un token que alguien revocó.
	 */
	@Test
	void borraLasRevocacionesVencidasYConservaLasVigentes() {
		Long usuarioId = crearUsuario();
		String vencida = revocar(usuarioId, OffsetDateTime.now().minusDays(1));
		String vigente = revocar(usuarioId, OffsetDateTime.now().plusDays(3));

		purga.purgarVencidos();

		assertThat(tokenRevocadoRepository.existsByTokenJti(vencida)).isFalse();
		assertThat(tokenRevocadoRepository.existsByTokenJti(vigente)).isTrue();
	}

	/** El borde: una revocación que vence dentro de un rato todavía tiene trabajo que hacer. */
	@Test
	void noBorraUnaRevocacionQueVencePorPocoTiempoMas() {
		Long usuarioId = crearUsuario();
		String porVencer = revocar(usuarioId, OffsetDateTime.now().plusMinutes(1));

		purga.purgarVencidos();

		assertThat(tokenRevocadoRepository.existsByTokenJti(porVencer)).isTrue();
	}

	/** Correrla dos veces seguidas no falla ni borra de más: importa porque el cron puede solaparse. */
	@Test
	void correrlaDosVecesSeguidasEsInofensivo() {
		Long usuarioId = crearUsuario();
		String vigente = revocar(usuarioId, OffsetDateTime.now().plusDays(3));
		revocar(usuarioId, OffsetDateTime.now().minusHours(2));

		purga.purgarVencidos();
		int segunda = purga.purgarVencidos();

		assertThat(segunda).isZero();
		assertThat(tokenRevocadoRepository.existsByTokenJti(vigente)).isTrue();
	}
}
