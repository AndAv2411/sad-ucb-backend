package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioSeccion;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Un ciclo del cuestionario armado como se ve (V61, P3 y P4): primero las preguntas sin sección y después cada sección en
 * su orden, cada grupo con sus preguntas en orden ({@code orden}, con el id de desempate), y un número corrido en todo el
 * ciclo. Es la misma regla que {@code armarCuestionario} del frontend (`lib/cuestionario.ts`); las dos tienen un test con
 * el mismo caso para que no se separen. Una pregunta de una sección que no está en la lista cuenta como sin sección.
 */
public final class OrdenCuestionario {

	private OrdenCuestionario() {}

	public record Item(int numero, PreguntaCuestionario pregunta) {
	}

	/** {@code seccion} null: el grupo de las preguntas sin sección. */
	public record Grupo(CuestionarioSeccion seccion, List<Item> preguntas) {
	}

	private static final Comparator<PreguntaCuestionario> POR_ORDEN =
			Comparator.comparingInt(PreguntaCuestionario::getOrden).thenComparing(PreguntaCuestionario::getId);

	/** Las preguntas y las secciones tienen que ser del mismo ciclo; los grupos sin preguntas no se devuelven. */
	public static List<Grupo> armar(List<PreguntaCuestionario> preguntas, List<CuestionarioSeccion> secciones) {
		List<CuestionarioSeccion> ordenadas = secciones.stream()
				.sorted(Comparator.comparingInt(CuestionarioSeccion::getOrden).thenComparing(CuestionarioSeccion::getId))
				.toList();
		Set<Long> ids = ordenadas.stream().map(CuestionarioSeccion::getId).collect(Collectors.toSet());
		Map<Long, List<PreguntaCuestionario>> porSeccion = new LinkedHashMap<>();
		porSeccion.put(null, new ArrayList<>());
		ordenadas.forEach(s -> porSeccion.put(s.getId(), new ArrayList<>()));
		for (PreguntaCuestionario p : preguntas.stream().sorted(POR_ORDEN).toList()) {
			Long clave = p.getSeccionId() != null && ids.contains(p.getSeccionId()) ? p.getSeccionId() : null;
			porSeccion.get(clave).add(p);
		}
		Map<Long, CuestionarioSeccion> seccionDe = ordenadas.stream()
				.collect(Collectors.toMap(CuestionarioSeccion::getId, s -> s));
		List<Grupo> grupos = new ArrayList<>();
		int numero = 0;
		for (Map.Entry<Long, List<PreguntaCuestionario>> e : porSeccion.entrySet()) {
			if (e.getValue().isEmpty()) {
				continue;
			}
			List<Item> items = new ArrayList<>();
			for (PreguntaCuestionario p : e.getValue()) {
				items.add(new Item(++numero, p));
			}
			grupos.add(new Grupo(e.getKey() == null ? null : seccionDe.get(e.getKey()), items));
		}
		return grupos;
	}
}
