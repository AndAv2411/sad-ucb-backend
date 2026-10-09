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

	/**
	 * Solo se serializan escalares. Cualquier otro objeto se reemplaza por el nombre de su tipo.
	 *
	 * <p>No es purismo: hasta el 2026-09-20 acá se llamaba {@code toString()} sobre cualquier
	 * parámetro, así que anotar un método que recibiera un DTO con una contraseña —por ejemplo
	 * {@code UsuarioCreateRequest}— habría escrito esa contraseña en la bitácora sin que nadie lo
	 * notara. Hoy ningún método anotado recibe objetos (son ids, {@code usuarioId} y un comentario),
	 * así que esto no pierde información: cierra el agujero antes de que alguien lo abra.
	 *
	 * <p>Cuando haga falta auditar el contenido de un objeto, el camino es {@link AuditoriaService},
	 * donde el detalle se arma campo por campo y se elige qué se guarda.
	 */
	private String valorJson(Object valor) {
		if (valor == null) {
			return "null";
		}
		if (valor instanceof Number || valor instanceof Boolean) {
			return valor.toString();
		}
		if (valor instanceof CharSequence || valor instanceof Enum<?>) {
			// Con los saltos de línea escapados: un comentario de dos renglones al observar era un 500 (2026-10-09).
			return "\"" + AuditoriaService.escaparJson(valor.toString()) + "\"";
		}
		return "\"(" + valor.getClass().getSimpleName() + " no serializado)\"";
	}
}
