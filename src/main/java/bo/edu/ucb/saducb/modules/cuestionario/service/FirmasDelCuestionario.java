package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.common.exception.FirmaBloqueadaException;
import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioRespuesta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioRespuestaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.service.CondicionDeFirma;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Las firmas de la 3.1 según sus preguntas (V48, decisión del autor del 2026-10-01): no se firma con preguntas sin
 * resolver, leído así:
 *
 * <ul>
 *   <li><b>Preparado</b>: sin preguntas rechazadas, que hay que corregir antes de entregar. Las pendientes sí pueden
 *       quedar: son justamente lo que el revisor revisa después.
 *   <li><b>Revisado</b> y <b>Aprobado</b>: sin pendientes ni rechazadas, y con todas las aprobadas respondidas en el
 *       llenado (V62, decisión del autor del 2026-10-15): después de «Revisado» el contenido no cambia, y una pregunta
 *       sin responder quedaría así en lo revisado.
 * </ul>
 *
 * Una 3.1 sin preguntas se firma como antes: los archivos de cuestionario siguen valiendo. Solo depende del repositorio
 * (ver {@link CondicionDeFirma}).
 */
@Component
public class FirmasDelCuestionario implements CondicionDeFirma {

	static final String CODIGO_FASE = "3.1";

	private final PreguntaCuestionarioRepository preguntaRepository;
	private final CuestionarioRespuestaRepository respuestaRepository;

	public FirmasDelCuestionario(
			PreguntaCuestionarioRepository preguntaRepository, CuestionarioRespuestaRepository respuestaRepository) {
		this.preguntaRepository = preguntaRepository;
		this.respuestaRepository = respuestaRepository;
	}

	@Override
	public void verificar(Fase fase, Firma firma) {
		if (!CODIGO_FASE.equals(fase.getCodigo())) {
			return;
		}
		List<PreguntaCuestionario> preguntas = preguntaRepository.findByFaseIdOrderByCreadoEnAscIdAsc(fase.getId());
		List<String> faltas = new ArrayList<>();
		if (firma != Firma.PREPARAR) {
			describir(preguntas, enEstado(EstadoPregunta.PENDIENTE), "pendiente", "pendientes").ifPresent(faltas::add);
		}
		describir(preguntas, enEstado(EstadoPregunta.RECHAZADA), "rechazada", "rechazadas").ifPresent(faltas::add);
		if (firma != Firma.PREPARAR) {
			Set<Long> respondidas = respuestaRepository.findByFaseId(fase.getId()).stream()
					.map(CuestionarioRespuesta::getPreguntaId)
					.collect(Collectors.toSet());
			describir(
							preguntas,
							enEstado(EstadoPregunta.APROBADA).and(p -> !respondidas.contains(p.getId())),
							"aprobada sin responder",
							"aprobadas sin responder")
					.ifPresent(faltas::add);
		}
		if (faltas.isEmpty()) {
			return;
		}
		String queda = faltas.size() == 1 && faltas.get(0).startsWith("1 ") ? "queda " : "quedan ";
		String mensaje = "No se puede " + firma.accion() + " la sub-fase: en el cuestionario " + queda
				+ String.join(" y ", faltas) + ".";
		if (firma == Firma.PREPARAR) {
			long rechazadas = preguntas.stream().filter(p -> p.getEstado() == EstadoPregunta.RECHAZADA).count();
			mensaje += (rechazadas == 1 ? " Corrígela" : " Corrígelas") + " antes de entregarla a revisión.";
		}
		throw new FirmaBloqueadaException(mensaje);
	}

	private static Predicate<PreguntaCuestionario> enEstado(EstadoPregunta estado) {
		return p -> p.getEstado() == estado;
	}

	/** «2 preguntas pendientes (Ventas: 1, Compras: 1)», o nada si ninguna cumple la condición. */
	private static Optional<String> describir(
			List<PreguntaCuestionario> preguntas, Predicate<PreguntaCuestionario> cuales, String singular, String plural) {
		Map<String, Long> porCiclo = preguntas.stream()
				.filter(cuales)
				.collect(Collectors.groupingBy(
						p -> p.getCicloNombre() == null ? "sin ciclo" : p.getCicloNombre(),
						LinkedHashMap::new,
						Collectors.counting()));
		long total = porCiclo.values().stream().mapToLong(Long::longValue).sum();
		if (total == 0) {
			return Optional.empty();
		}
		String detalle = porCiclo.entrySet().stream()
				.map(e -> e.getKey() + ": " + e.getValue())
				.collect(Collectors.joining(", "));
		return Optional.of(
				total + (total == 1 ? " pregunta " + singular : " preguntas " + plural) + " (" + detalle + ")");
	}
}
