package bo.edu.ucb.saducb.modules.flujograma.service;

import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.flujograma.entity.EstadoFlujograma;
import bo.edu.ucb.saducb.modules.flujograma.entity.FlujogramaRevision;
import bo.edu.ucb.saducb.modules.flujograma.repository.FlujogramaRevisionRepository;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * En qué está el flujograma de cada ciclo de la 3.2 (V63, P8). Es el único lugar que lo decide: lo usan el listado, la
 * revisión y las firmas ({@link FirmasDelFlujograma}), así que no pueden decir cosas distintas.
 *
 * <ul>
 *   <li>Cuentan los ciclos con al menos un flujograma vigente en la 3.2. Uno sin flujograma no tiene nada que revisar
 *       ni bloquea firmas; los archivos sin ciclo tampoco entran (no hay a qué ciclo aprobarlos).
 *   <li>La decisión guardada vale si se tomó sobre los mismos archivos vigentes de ahora. Subir otro, una versión nueva
 *       (también al guardar desde el editor) o borrar uno la deja sin efecto: el ciclo vuelve a estar pendiente sin que
 *       ningún camino de {@code EvidenciaService} tenga que acordarse de reiniciarla.
 * </ul>
 *
 * <p>Solo depende de repositorios, como {@code FirmasDelCuestionario}: {@code FaseService} recibe las condiciones de
 * firma, y depender de él sería un ciclo.
 */
@Component
public class FlujogramasDeLaFase {

	public static final String CODIGO_FASE = "3.2";

	/** Un ciclo con flujogramas: sus archivos vigentes (ordenados), la decisión si sigue valiendo, y el estado. */
	public record CicloConFlujograma(
			Long cicloId,
			String cicloNombre,
			List<Long> evidenciaIds,
			Optional<FlujogramaRevision> revision,
			EstadoFlujograma estado) {}

	private final EvidenciaRepository evidenciaRepository;
	private final FlujogramaRevisionRepository revisionRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;

	public FlujogramasDeLaFase(
			EvidenciaRepository evidenciaRepository,
			FlujogramaRevisionRepository revisionRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository) {
		this.evidenciaRepository = evidenciaRepository;
		this.revisionRepository = revisionRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
	}

	/** Los ciclos con flujogramas vigentes en la sub-fase, por nombre. */
	public List<CicloConFlujograma> de(Fase fase) {
		Map<Long, List<Long>> vigentes = evidenciaRepository
				.buscar(fase.getProyectoId(), ContextoEvidencia.FLUJOGRAMA, null, fase.getId())
				.stream()
				.filter(e -> e.getCicloId() != null)
				.collect(Collectors.groupingBy(
						Evidencia::getCicloId,
						Collectors.mapping(Evidencia::getId, Collectors.collectingAndThen(Collectors.toList(), ids -> ids.stream().sorted().toList()))));
		if (vigentes.isEmpty()) {
			return List.of();
		}
		Map<Long, FlujogramaRevision> revisiones = revisionRepository.findByFaseId(fase.getId()).stream()
				.collect(Collectors.toMap(FlujogramaRevision::getCicloId, Function.identity()));
		Map<Long, String> nombres = cicloAuditoriaRepository.findAllById(vigentes.keySet()).stream()
				.collect(Collectors.toMap(CicloAuditoria::getId, CicloAuditoria::getNombre));
		return vigentes.entrySet().stream()
				.map(e -> {
					Optional<FlujogramaRevision> revision = Optional.ofNullable(revisiones.get(e.getKey()))
							.filter(r -> comoIds(r.getEvidenciaIds()).equals(new HashSet<>(e.getValue())));
					return new CicloConFlujograma(
							e.getKey(),
							nombres.getOrDefault(e.getKey(), "Ciclo #" + e.getKey()),
							e.getValue(),
							revision,
							revision.map(FlujogramaRevision::getEstado).orElse(EstadoFlujograma.PENDIENTE));
				})
				.sorted(Comparator.comparing(CicloConFlujograma::cicloNombre, String.CASE_INSENSITIVE_ORDER)
						.thenComparing(CicloConFlujograma::cicloId))
				.toList();
	}

	/**
	 * Los ids de una columna JSON. Por las dudas de cómo los lea Jackson (un número chico puede llegar como
	 * {@code Integer}), se normalizan a {@code Long} antes de comparar.
	 */
	static Set<Long> comoIds(List<?> ids) {
		return ids.stream().map(id -> ((Number) id).longValue()).collect(Collectors.toSet());
	}
}
