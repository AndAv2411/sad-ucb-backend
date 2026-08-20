package bo.edu.ucb.saducb.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

@OpenAPIDefinition(
		info = @Info(
				title = "SAD-UCB API",
				description = "Sistema de Auditoría Digital UCB — plataforma de gestión de la planificación de "
						+ "auditoría financiera para la Carrera de Contaduría Pública de la UCB.",
				version = "v1"))
@SecurityScheme(
		name = "bearerAuth",
		type = SecuritySchemeType.HTTP,
		scheme = "bearer",
		bearerFormat = "JWT",
		description = "Access token obtenido de POST /api/v1/auth/login o /api/v1/auth/refresh")
public class OpenApiConfig {
}
