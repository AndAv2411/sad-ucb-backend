package bo.edu.ucb.saducb.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import bo.edu.ucb.saducb.modules.sistema.service.RegistroSistemaService;
import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Revisión del 2026-11-29 (#8): dos {@code /auth/refresh} simultáneos con el mismo token pasan los dos la comprobación
 * de «ya usado», y el segundo choca con el UNIQUE de {@code token_revocado.token_jti} al revocarlo. Eso es un refresh
 * repetido —una sesión que ya no vale—, no un error del servidor: 401, como cualquier refresh ya canjeado, y no un 500
 * con código de referencia. No hay doble canje: el segundo nunca emite tokens.
 */
class RefreshSimultaneoTest {

	private final GlobalExceptionHandler manejador = new GlobalExceptionHandler(mock(RegistroSistemaService.class));

	private static DataIntegrityViolationException violacion(String constraint) {
		return new DataIntegrityViolationException(
				"could not execute statement",
				new ConstraintViolationException("duplicate key", new SQLException("duplicate key"), constraint));
	}

	@Test
	void elSegundoRefreshSimultaneoEsUnaSesionInvalidaYNoUnErrorDelServidor() {
		ProblemDetail problema =
				manejador.manejarViolacionDeIntegridad(violacion("token_revocado_token_jti_key"), new MockHttpServletRequest());

		// Lo mismo que responde un refresh ya canjeado (TokenInvalidoException).
		assertThat(problema.getStatus()).isEqualTo(401);
		assertThat(problema.getTitle()).isEqualTo("Token inválido");
		assertThat(problema.getDetail()).isEqualTo("El refresh token ya fue utilizado o revocado");
	}

	@Test
	void otraViolacionSigueSiendoUnErrorInesperado() {
		ProblemDetail problema =
				manejador.manejarViolacionDeIntegridad(violacion("otra_constraint"), new MockHttpServletRequest());

		assertThat(problema.getStatus()).isEqualTo(500);
	}
}
