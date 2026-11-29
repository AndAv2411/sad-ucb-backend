package bo.edu.ucb.saducb.modules.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Revisión del 2026-11-29 (#3): el registro con contraseña no comprobaba que la persona fuera dueña del correo, así que
 * desde internet cualquiera registraba un @ucb.edu.bo ajeno y recibía sus invitaciones. Mientras no haya verificación
 * por correo, las cuentas nuevas se crean solo con Google (sad-ucb.registro.con-password, apagado por defecto). Entrar
 * con una cuenta que ya tiene contraseña no cambia.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RegistroSoloConGoogleTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Test
	void elRegistroConContrasenaEstaApagadoPorDefectoYNoCreaLaCuenta() throws Exception {
		String email = "ajeno-" + UUID.randomUUID() + "@ucb.edu.bo";

		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Alguien\",\"email\":\"%s\",\"password\":\"clave12345\"}".formatted(email)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.title").value("Registro con Google"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Google")));

		assertThat(usuarioRepository.findByEmail(email)).isEmpty();
	}
}
