package bo.edu.ucb.saducb.modules.sistema.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.SecureRandom;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Una referencia corta por petición (V66, «Estado del sistema»): va en la cabecera {@code X-Referencia}, en el MDC de
 * los logs ({@code [ref]} en cada línea) y, si algo falla, en el mensaje al usuario y en {@code registro_sistema}. Así,
 * «me salió un error, ref. A7F3K2QD» lleva directo a lo que pasó.
 *
 * <p>Va primero, antes de la cadena de Spring Security, para que también los 401 y 403 lleven la cabecera. La cabecera
 * se pone antes de seguir (después, con la respuesta ya enviada, no se puede) y el MDC se limpia al final: los hilos se
 * reusan y la referencia de una petición aparecería en los logs de otra.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReferenciaFiltro extends OncePerRequestFilter {

	public static final String CABECERA = "X-Referencia";
	public static final String CLAVE_MDC = "ref";

	/** Sin 0/O ni 1/I: se dicta por teléfono o se copia de una captura sin confundirse. */
	private static final char[] ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
	private static final SecureRandom AZAR = new SecureRandom();

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String referencia = nueva();
		response.setHeader(CABECERA, referencia);
		MDC.put(CLAVE_MDC, referencia);
		try {
			chain.doFilter(request, response);
		} finally {
			MDC.remove(CLAVE_MDC);
		}
	}

	/** La de la petición en curso, o null fuera de una petición. */
	public static String actual() {
		return MDC.get(CLAVE_MDC);
	}

	static String nueva() {
		char[] r = new char[8];
		for (int i = 0; i < r.length; i++) {
			r[i] = ALFABETO[AZAR.nextInt(ALFABETO.length)];
		}
		return new String(r);
	}
}
