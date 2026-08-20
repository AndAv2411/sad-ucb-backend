package bo.edu.ucb.saducb.modules.seguridad.config;

import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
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
		this.email = email;
		this.password = password;
	}

	@Override
	public void run(String... args) {
		if (usuarioRepository.existsByRolSistema(RolSistema.SUPERADMIN)) {
			return;
		}
		Usuario admin = new Usuario();
		admin.setNombre(nombre);
		admin.setEmail(email);
		admin.setPasswordHash(passwordEncoder.encode(password));
		admin.setRolSistema(RolSistema.SUPERADMIN);
		admin.setActivo(true);
		usuarioRepository.save(admin);
		log.info("SUPERADMIN inicial creado: {}", email);
	}
}
