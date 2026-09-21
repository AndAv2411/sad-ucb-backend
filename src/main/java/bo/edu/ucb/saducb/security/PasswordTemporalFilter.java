package bo.edu.ucb.saducb.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Mientras una cuenta tenga la contraseña que le generó un ADMINISTRADOR, no puede usar el sistema:
 * solo ver su perfil, definir una contraseña propia y cerrar sesión.
 *
 * <p><b>Por qué existe este filtro y no alcanza con el guard del frontend.</b> El frontend manda a
 * la pantalla de "definir contraseña" y no deja ir a ninguna otra, pero eso es una cortesía de la
 * interfaz: se saltea llamando la API directo. Si la obligación viviera solo ahí, "el usuario está
 * obligado a cambiarla" sería una afirmación falsa, y con ella se cae el motivo entero de que la
 * contraseña sea temporal — que el administrador deje de conocer una credencial usable de otra
 * persona. Es el mismo criterio con el que está construido el administrador en solo lectura: el
 * frontend espeja lo que el backend aplica, no lo reemplaza.
 *
 * <p><b>El cuerpo de la respuesta tiene que ser distinguible de un 403 de permisos</b>, y por eso
 * lleva su propio {@code title} en vez de reusar el de {@code accessDeniedHandler}. Del lado del
 * frontend, un 403 cualquiera cuenta como "sesión rechazada" y termina cerrando la sesión: con un
 * 403 genérico, este candado <b>expulsaría</b> al usuario en vez de encerrarlo, que es exactamente
 * lo contrario de lo que se busca. La forma es la misma {@code problem+json} (RFC 7807) que usa
 * todo el resto de la API.
 *
 * <p>Va <b>después</b> de {@link JwtAuthenticationFilter}, por dos motivos: lee el flag del
 * {@link CustomUserDetails} que ese filtro ya cargó (nunca una consulta nueva — sería un SELECT
 * extra en cada request de toda la aplicación), y quedar después del filtro de CORS es lo que hace
 * que este 403 salga con las cabeceras de CORS puestas. Sin eso el navegador reporta un error de
 * CORS en lugar del 403, y el frontend nunca llega a ver el motivo.
 */
@Component
public class PasswordTemporalFilter extends OncePerRequestFilter {

	/**
	 * Lo único que se puede hacer con una contraseña temporal.
	 *
	 * <p>{@code /auth/logout} está acá a propósito: sin él, alguien que copió mal la contraseña
	 * quedaría atrapado en una pantalla sin navegación y sin salida. {@code /auth/refresh} no hace
	 * falta — es público y llega sin usuario autenticado, así que este filtro ni lo mira; conviene
	 * que siga funcionando, porque el access token dura 30 minutos y la persona puede tardar en
	 * elegir una contraseña.
	 */
	private static final Set<String> PERMITIDAS =
			Set.of("/api/v1/auth/me", "/api/v1/auth/cambiar-password", "/api/v1/auth/logout");

	private static final String CUERPO =
			"""
			{"status":403,"title":"Contraseña temporal","detail":"Tu contraseña la restableció un administrador. Define una propia para volver a usar el sistema."}""";

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		if (tienePasswordTemporal() && !PERMITIDAS.contains(rutaDe(request))) {
			response.setStatus(HttpStatus.FORBIDDEN.value());
			response.setCharacterEncoding("UTF-8");
			response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
			response.getWriter().write(CUERPO);
			return;
		}
		filterChain.doFilter(request, response);
	}

	/**
	 * Ruta de la petición dentro de la aplicación.
	 *
	 * <p>Se arma con {@code getRequestURI()} menos el context path, y <b>no</b> con
	 * {@code getServletPath()}: ese devuelve cadena vacía cuando el servlet está mapeado en la raíz,
	 * que es el caso acá. Con él, la lista blanca no coincidía con nada y el candado terminaba
	 * bloqueando también las tres rutas que tiene que dejar pasar — encerrando al usuario sin
	 * salida. Lo atraparon los tests del candado.
	 */
	private String rutaDe(HttpServletRequest request) {
		String contexto = request.getContextPath();
		String uri = request.getRequestURI();
		return contexto == null || contexto.isEmpty() ? uri : uri.substring(contexto.length());
	}

	/**
	 * Solo actúa sobre peticiones ya autenticadas. Un preflight {@code OPTIONS} no lleva
	 * {@code Authorization}, y los endpoints públicos tampoco: todos esos pasan de largo.
	 */
	private boolean tienePasswordTemporal() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		return autenticacion != null
				&& autenticacion.getPrincipal() instanceof CustomUserDetails detalles
				&& detalles.getUsuario().isPasswordTemporal();
	}
}
