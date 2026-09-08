package bo.edu.ucb.saducb.security;

import bo.edu.ucb.saducb.common.exception.TokenInvalidoException;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.TokenRevocadoRepository;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String PREFIJO_BEARER = "Bearer ";

	private final JwtService jwtService;
	private final UsuarioRepository usuarioRepository;
	private final TokenRevocadoRepository tokenRevocadoRepository;

	public JwtAuthenticationFilter(
			JwtService jwtService,
			UsuarioRepository usuarioRepository,
			TokenRevocadoRepository tokenRevocadoRepository) {
		this.jwtService = jwtService;
		this.usuarioRepository = usuarioRepository;
		this.tokenRevocadoRepository = tokenRevocadoRepository;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		String header = request.getHeader("Authorization");
		if (header != null && header.startsWith(PREFIJO_BEARER)) {
			String token = header.substring(PREFIJO_BEARER.length());
			autenticarSiValido(token, request);
		}
		filterChain.doFilter(request, response);
	}

	private void autenticarSiValido(String token, HttpServletRequest request) {
		try {
			Claims claims = jwtService.validarYObtenerClaims(token, TipoToken.ACCESS);
			String jti = claims.getId();
			if (tokenRevocadoRepository.existsByTokenJti(jti)) {
				return;
			}
			Long usuarioId = jwtService.obtenerUsuarioId(claims);
			Optional<Usuario> usuario = usuarioRepository.findById(usuarioId);
			if (usuario.isEmpty() || !usuario.get().isActivo()) {
				return;
			}
			if (jwtService.obtenerGeneracion(claims) != usuario.get().getTokenGeneracion()) {
				return;
			}
			CustomUserDetails userDetails = new CustomUserDetails(usuario.get());
			UsernamePasswordAuthenticationToken authentication =
					new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
			authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
			SecurityContextHolder.getContext().setAuthentication(authentication);
		} catch (TokenInvalidoException ex) {
			SecurityContextHolder.clearContext();
		}
	}
}
