package bo.edu.ucb.saducb.modules.fase;

import java.util.Map;
import java.util.Set;

/**
 * Los apartados de las fichas de texto que se pueden marcar como completos (V46, 2026-10-04), por código de sub-fase.
 * Son los campos de texto y las listas de cada formulario, con el nombre que tienen en su DTO. Una clave que no está
 * acá —o una sub-fase sin ficha— responde 400: la tabla no tiene por qué llenarse de marcas de cosas que no existen.
 *
 * <p>La 2.2 no está: su pantalla no lleva marcas (pedido del autor, «la 2.2 no tanto»).
 */
public final class ApartadosDeFicha {

	public static final Map<String, Set<String>> POR_SUB_FASE = Map.of(
			"1.1", Set.of(
					"sectorEconomico",
					"marcoRegulatorio",
					"marcoNormativo",
					"factoresEconomicosActuales",
					"objetivosEstrategias",
					"cumplimientoLeyes",
					"competidores"),
			"1.2", Set.of(
					"actividadPrincipal", "estructuraPropiedad", "principalesClientes", "entornoTi", "partesRelacionadas"),
			"2.1", Set.of("objetivoPrincipal", "objetivosEspecificos", "alcanceTrabajo", "enfoqueAuditoria", "equipo"));

	public static boolean existe(String codigoSubFase, String clave) {
		return POR_SUB_FASE.getOrDefault(codigoSubFase, Set.of()).contains(clave);
	}

	private ApartadosDeFicha() {
	}
}
