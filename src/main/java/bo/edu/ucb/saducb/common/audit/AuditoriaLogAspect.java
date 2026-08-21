package bo.edu.ucb.saducb.common.audit;

import bo.edu.ucb.saducb.security.CustomUserDetails;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AuditoriaLogAspect {

	private final AuditoriaLogRepository auditoriaLogRepository;

	public AuditoriaLogAspect(AuditoriaLogRepository auditoriaLogRepository) {
		this.auditoriaLogRepository = auditoriaLogRepository;
	}

	@AfterReturning(pointcut = "@annotation(auditable)", returning = "resultado")
	public void auditar(JoinPoint joinPoint, Auditable auditable, Object resultado) {
		Long proyectoId = resultado instanceof TieneProyectoId t ? t.getProyectoId() : null;
		AuditoriaLog log = new AuditoriaLog(usuarioActual(), proyectoId, auditable.accion(), detalleDesdeParametros(joinPoint));
		auditoriaLogRepository.save(log);
	}

	private Long usuarioActual() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails userDetails) {
			return userDetails.getUsuario().getId();
		}
		return null;
	}

	private String detalleDesdeParametros(JoinPoint joinPoint) {
		MethodSignature signature = (MethodSignature) joinPoint.getSignature();
		String[] nombres = signature.getParameterNames();
		Object[] valores = joinPoint.getArgs();
		StringBuilder json = new StringBuilder("{");
		for (int i = 0; i < nombres.length; i++) {
			if (i > 0) {
				json.append(',');
			}
			json.append('"').append(nombres[i]).append("\":").append(valorJson(valores[i]));
		}
		return json.append('}').toString();
	}

	private String valorJson(Object valor) {
		if (valor == null) {
			return "null";
		}
		if (valor instanceof Number || valor instanceof Boolean) {
			return valor.toString();
		}
		return "\"" + valor.toString().replace("\"", "\\\"") + "\"";
	}
}
