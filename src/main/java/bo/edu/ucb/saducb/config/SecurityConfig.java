package bo.edu.ucb.saducb.config;

import bo.edu.ucb.saducb.security.JwtAuthenticationFilter;
import bo.edu.ucb.saducb.security.PasswordTemporalFilter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	private final JwtAuthenticationFilter jwtAuthenticationFilter;
	private final PasswordTemporalFilter passwordTemporalFilter;

	@Value("${sad-ucb.cors.allowed-origins}")
	private String corsAllowedOriginsCsv;

	public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter, PasswordTemporalFilter passwordTemporalFilter) {
		this.jwtAuthenticationFilter = jwtAuthenticationFilter;
		this.passwordTemporalFilter = passwordTemporalFilter;
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http.csrf(AbstractHttpConfigurer::disable)
				.cors(cors -> cors.configurationSource(corsConfigurationSource()))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(
								"/api/v1/auth/register",
								"/api/v1/auth/login",
								"/api/v1/auth/google",
								"/api/v1/auth/google/registro",
								"/api/v1/auth/refresh",
								"/actuator/health",
								"/actuator/health/**",
								"/swagger-ui/**",
								"/swagger-ui.html",
								"/v3/api-docs/**",
								"/error")
						.permitAll()
						.requestMatchers("/api/v1/usuarios/**")
						.hasRole("ADMINISTRADOR")
						.anyRequest()
						.authenticated())
				.exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
						.accessDeniedHandler(accessDeniedHandler()))
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
				// Después del de JWT, no antes: lee el usuario que ese filtro deja en el contexto, y
				// quedar acá es lo que hace que su 403 salga con las cabeceras de CORS puestas.
				.addFilterAfter(passwordTemporalFilter, JwtAuthenticationFilter.class);
		return http.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	private CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(List.of(corsAllowedOriginsCsv.split(",")));
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		// ngrok-skip-browser-warning: lo manda el frontend cuando el backend está detrás de un túnel de ngrok (prueba piloto
		// del 2026-10-19); sin ella, el plan gratuito contesta con una página de aviso en lugar de la API.
		config.setAllowedHeaders(List.of("Authorization", "Content-Type", "ngrok-skip-browser-warning"));
		// Sin esto, el navegador no le deja leer al frontend (otro origen) el nombre del archivo de las descargas, y
		// todas bajaban con el nombre genérico de la pantalla (encontrado el 2026-10-15 con el cuestionario en Word).
		// X-Referencia (V66): la referencia de cada petición, que el frontend muestra con un error.
		config.setExposedHeaders(List.of("Content-Disposition", "X-Referencia"));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);
		return source;
	}

	private AccessDeniedHandler accessDeniedHandler() {
		return (request, response, ex) -> {
			response.setStatus(HttpStatus.FORBIDDEN.value());
			response.setCharacterEncoding("UTF-8");
			response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
			response.getWriter().write(
					"""
					{"status":403,"title":"Acceso denegado","detail":"No tienes permisos para esta operación"}""");
		};
	}
}
