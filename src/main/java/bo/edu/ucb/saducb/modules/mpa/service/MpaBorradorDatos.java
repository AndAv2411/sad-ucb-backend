package bo.edu.ucb.saducb.modules.mpa.service;

import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecurso;
import bo.edu.ucb.saducb.modules.alcance.entity.TipoEntregable;
import bo.edu.ucb.saducb.modules.asunto.dto.AsuntoClaveResponse;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.programa.dto.ProcedimientoResponse;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.entity.MaterialidadEspecifica;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import java.util.List;

/** Todos los campos que no vienen de una fase con datos cargados llegan null / lista vacía. */
public record MpaBorradorDatos(
		Proyecto proyecto,
		EntornoExterno entornoExterno,
		List<String> competidores,
		NaturalezaEntidad naturalezaEntidad,
		AlcanceObjetivo alcanceObjetivo,
		List<EquipoEncargo> equipo,
		TiempoRecurso tiempoRecurso,
		List<String> sucursales,
		List<TipoEntregable> entregables,
		Materialidad materialidad,
		List<MaterialidadEspecifica> cuentasMateriales,
		List<Riesgo> riesgos,
		/** Los asuntos clave de auditoría de la 5.1 (V53), en el orden en que se escribieron. */
		List<AsuntoClaveResponse> asuntosClave,
		/** El programa de auditoría de 5.3 (2026-09-29), con los nombres ya resueltos. */
		List<ProcedimientoResponse> procedimientos,
		long cantidadCuestionarios,
		List<FlujogramaAnexo> flujogramas,
		List<String> mapasCalorAnexo,
		/** V70: el entendimiento de los ciclos que lo tienen escrito en la 3.2, por nombre de ciclo. */
		List<EntendimientoCiclo> entendimientos,
		/** V71: la declaración de independencia de cada miembro del proyecto, por nombre. */
		List<IndependenciaMiembro> independencia,
		/** V72: los factores de riesgo de fraude marcados «Sí» en la 4.3 y la conclusión; null si nunca se guardó. */
		Fraude fraude) {

	/** Un flujograma subido (3.2), para listarlo en el anexo del MPA — el usuario pega/adjunta la imagen a mano. */
	public record FlujogramaAnexo(String nombreArchivo, String cicloNombre) {
	}

	/** La narrativa del proceso y la prueba de recorrido de un ciclo (V70); cualquiera de las dos puede faltar. */
	public record EntendimientoCiclo(String cicloNombre, String narrativaProceso, String pruebaRecorrido) {
	}

	/** La declaración de independencia de un miembro (V71); {@code situacion}, si la informó. */
	public record IndependenciaMiembro(String nombre, String rol, boolean declarada, String situacion) {
	}

	/** Un factor de riesgo de fraude presente (V72): su grupo de la NIA 240, su texto y la observación del equipo. */
	public record FactorPresente(String grupo, String texto, String observacion) {
	}

	/** La evaluación de los factores de riesgo de fraude de la 4.3 (V72). */
	public record Fraude(List<FactorPresente> presentes, String conclusion) {
	}
}
