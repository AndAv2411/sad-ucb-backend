package bo.edu.ucb.saducb.modules.actividad.entity;

import java.util.Arrays;
import java.util.List;

/**
 * Lo que queda en la bitácora del proyecto (V59, pedido del autor del 2026-10-09): lo esencial del trabajo, no cada
 * guardado de un formulario. Las notas (privadas entre dos personas) y las evaluaciones (de la dirección) no entran.
 * Cada tipo dice qué trae en {@code detalle}; los textos libres van recortados a
 * {@link bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService#MAX_EXTRACTO}.
 */
public enum TipoActividad {
	/** El primer guardado de una sub-fase «Por iniciar» (V41). */
	FASE_INICIADA(GrupoActividad.FIRMAS),
	FASE_PREPARADA(GrupoActividad.FIRMAS),
	FASE_REVISADA(GrupoActividad.FIRMAS),
	REVISION_DESHECHA(GrupoActividad.FIRMAS),
	FASE_APROBADA(GrupoActividad.FIRMAS),
	/** {@code comentario}. */
	FASE_OBSERVADA(GrupoActividad.FIRMAS),
	FASE_RETIRADA(GrupoActividad.FIRMAS),
	/** {@code subFases}: cuántas había pendientes. */
	RECORDATORIO_ENVIADO(GrupoActividad.FIRMAS),

	/** {@code texto}, {@code ciclo} (sin ciclo, no viene); {@code delBanco} solo en lo reconstruido. */
	PREGUNTA_ESCRITA(GrupoActividad.PREGUNTAS),
	/** {@code cantidad}, {@code omitidas}, {@code ciclo}. Una entrada por vez, no una por pregunta. */
	PREGUNTAS_DESDE_BANCO(GrupoActividad.PREGUNTAS),
	/** {@code texto} (el nuevo), {@code ciclo}, {@code volvioAPendiente}. */
	PREGUNTA_EDITADA(GrupoActividad.PREGUNTAS),
	PREGUNTA_BORRADA(GrupoActividad.PREGUNTAS),
	PREGUNTA_APROBADA(GrupoActividad.PREGUNTAS),
	/** Además, {@code motivo}. */
	PREGUNTA_RECHAZADA(GrupoActividad.PREGUNTAS),
	/** Secciones del cuestionario (V61, P4). Reordenar no entra: no cambia qué se pregunta. */
	SECCION_CREADA(GrupoActividad.PREGUNTAS),
	SECCION_RENOMBRADA(GrupoActividad.PREGUNTAS),
	SECCION_BORRADA(GrupoActividad.PREGUNTAS),

	/** {@code nombre}, {@code ciclo}; {@code version} en las versiones nuevas. */
	ARCHIVO_SUBIDO(GrupoActividad.ARCHIVOS),
	ARCHIVO_NUEVA_VERSION(GrupoActividad.ARCHIVOS),
	ARCHIVO_BORRADO(GrupoActividad.ARCHIVOS),
	/** El flujograma de un ciclo de la 3.2 (V63, P8): {@code ciclo}; al rechazar, además {@code motivo}. */
	FLUJOGRAMA_APROBADO(GrupoActividad.ARCHIVOS),
	FLUJOGRAMA_RECHAZADO(GrupoActividad.ARCHIVOS),

	/** {@code nombre}; al renombrar, {@code de} y {@code a}; al borrar, {@code preguntas} si se llevó alguna. */
	CICLO_CREADO(GrupoActividad.CICLOS),
	CICLO_RENOMBRADO(GrupoActividad.CICLOS),
	CICLO_BORRADO(GrupoActividad.CICLOS),

	/** {@code nombre}. */
	PROYECTO_CREADO(GrupoActividad.EQUIPO),
	PROYECTO_EDITADO(GrupoActividad.EQUIPO),
	/** {@code nombre}, {@code rol}; al cambiar el rol, {@code de} y {@code a}. Nunca el correo. */
	MIEMBRO_AGREGADO(GrupoActividad.EQUIPO),
	MIEMBRO_ROL_CAMBIADO(GrupoActividad.EQUIPO),
	MIEMBRO_QUITADO(GrupoActividad.EQUIPO),
	/** V71: un miembro declaró su independencia; el detalle dice si informó una situación (no el texto). */
	INDEPENDENCIA_DECLARADA(GrupoActividad.EQUIPO),
	INVITACION_ENVIADA(GrupoActividad.EQUIPO),
	/** La escribe el invitado: {@code rol}. */
	INVITACION_ACEPTADA(GrupoActividad.EQUIPO),
	INVITACION_RECHAZADA(GrupoActividad.EQUIPO),
	INVITACION_CANCELADA(GrupoActividad.EQUIPO),

	/** {@code que} (RIESGO, PROCEDIMIENTO o ASUNTO_CLAVE), {@code titulo}, {@code justificacion}, {@code sinRespaldo}. */
	SUGERENCIA_IA_ACEPTADA(GrupoActividad.IA),

	/** {@code muestreo}, {@code registros}. */
	POBLACION_IMPORTADA(GrupoActividad.MUESTREO),
	/** {@code muestreo}, {@code tamano}, {@code semilla}. */
	MUESTRA_SORTEADA(GrupoActividad.MUESTREO),
	MUESTREO_BORRADO(GrupoActividad.MUESTREO),

	/** {@code condicion}. */
	HALLAZGO_CREADO(GrupoActividad.HALLAZGOS),
	HALLAZGO_BORRADO(GrupoActividad.HALLAZGOS),
	/** La revisión (V64, P5): {@code condicion}; al rechazar, además {@code motivo}. */
	HALLAZGO_ACEPTADO(GrupoActividad.HALLAZGOS),
	HALLAZGO_RECHAZADO(GrupoActividad.HALLAZGOS),
	/** Sus archivos (V65, P6): {@code condicion}, {@code nombre}; al vincular uno de una sub-fase, {@code fase}. */
	HALLAZGO_ARCHIVO_AGREGADO(GrupoActividad.HALLAZGOS),
	HALLAZGO_ARCHIVO_QUITADO(GrupoActividad.HALLAZGOS);

	private final GrupoActividad grupo;

	TipoActividad(GrupoActividad grupo) {
		this.grupo = grupo;
	}

	public GrupoActividad getGrupo() {
		return grupo;
	}

	public static List<TipoActividad> delGrupo(GrupoActividad grupo) {
		return Arrays.stream(values()).filter(t -> t.grupo == grupo).toList();
	}
}
