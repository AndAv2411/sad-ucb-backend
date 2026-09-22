package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.modules.seguridad.repository.TokenRevocadoRepository;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Borra periódicamente las revocaciones de tokens que ya vencieron.
 *
 * <p><b>El problema que resuelve.</b> {@code token_revocado} solo crecía: cada cierre de sesión y
 * cada rotación de refresh token dejan una fila, y nada las limpiaba. La columna {@code expira_en}
 * existía desde el baseline para esto, pero <b>nunca se leía</b>: se escribía y ahí quedaba. Desde
 * el 2026-09-21 el logout escribe dos filas en vez de una (access y refresh), así que el ritmo se
 * duplicó.
 *
 * <p><b>Por qué borrarlas no debilita nada.</b> Una fila de esta tabla sirve para rechazar un token
 * que <i>todavía sería aceptable</i>. Pasado su {@code exp}, ese token lo rechaza igual la
 * validación de la firma, antes de que nadie consulte esta tabla: la fila deja de aportar. Se borran
 * solo las vencidas, nunca una vigente.
 *
 * <p>Corre una vez al día y de madrugada porque no hay ninguna urgencia: lo que se gana es espacio,
 * no corrección. El horario se puede cambiar con {@code sad-ucb.tokens.purga-cron}.
 */
@Service
public class PurgaTokensRevocados {

	private static final Logger log = LoggerFactory.getLogger(PurgaTokensRevocados.class);

	private final TokenRevocadoRepository tokenRevocadoRepository;

	public PurgaTokensRevocados(TokenRevocadoRepository tokenRevocadoRepository) {
		this.tokenRevocadoRepository = tokenRevocadoRepository;
	}

	/**
	 * @return cuántas filas se borraron, para poder probarlo sin esperar al reloj
	 */
	@Scheduled(cron = "${sad-ucb.tokens.purga-cron}")
	@Transactional
	public int purgarVencidos() {
		int borradas = tokenRevocadoRepository.borrarVencidosAntesDe(OffsetDateTime.now());
		if (borradas > 0) {
			log.info("Purga de token_revocado: {} revocaciones vencidas borradas", borradas);
		}
		return borradas;
	}
}
