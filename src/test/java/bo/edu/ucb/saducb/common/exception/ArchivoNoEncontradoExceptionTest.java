package bo.edu.ucb.saducb.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * El mensaje de esta excepción llega tal cual al cliente (GlobalExceptionHandler), así que no puede llevar la ruta
 * interna del storage. Hasta el 2026-09-16 la llevaba.
 */
class ArchivoNoEncontradoExceptionTest {

	@Test
	void elMensajeNoExponeLaRutaInternaPeroLaConservaParaElLog() {
		String ruta = "./data/evidencias/proyecto-7/3f2a9c.pdf";

		ArchivoNoEncontradoException ex = new ArchivoNoEncontradoException(ruta);

		assertThat(ex.getMessage()).doesNotContain(ruta).doesNotContain("storage").doesNotContain("data/");
		assertThat(ex.getRutaObjeto()).isEqualTo(ruta);
	}
}
