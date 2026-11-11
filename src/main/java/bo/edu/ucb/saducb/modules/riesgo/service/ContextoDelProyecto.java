package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.repository.AlcanceObjetivoRepository;
import bo.edu.ucb.saducb.modules.asunto.entity.AsuntoClave;
import bo.edu.ucb.saducb.modules.asunto.repository.AsuntoClaveRepository;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.hallazgo.entity.EstadoHallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.repository.HallazgoRepository;
import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoElementoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoRepository;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.riesgo.dto.EvaluacionFraudeResponse;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.entity.MaterialidadEspecifica;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadEspecificaRepository;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadRepository;
import bo.edu.ucb.saducb.shared.ia.Enmascarador;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import org.springframework.stereotype.Component;

/**
 * Lo que el equipo ya escribió en el proyecto, más allá del perfil y los cuestionarios, para que la IA lo tenga en
 * cuenta antes de sugerir (pedido del usuario, 2026-09-29). Lo usan los dos puntos del candado:
 *
 * <ul>
 *   <li><b>Materialidad (4.1)</b> con las cuentas y sus saldos: qué es grande en esta entidad.
 *   <li><b>Alcance y objetivos (2.1)</b>: qué entra en el encargo y qué no.
 *   <li><b>Hallazgos</b> del proyecto: riesgos que ya se concretaron.
 *   <li><b>Observaciones del revisor</b> todavía vigentes: lo que el supervisor pidió considerar.
 *   <li><b>Muestreo (4.2)</b>, solo para los procedimientos de 5.3: la prueba que ya está diseñada.
 *   <li><b>Asuntos clave (5.1)</b>, también solo para los procedimientos (2026-10-08): lo que más atención pide del
 *       encargo, y lo que el equipo ya dijo que hará el auditor.
 *   <li><b>Factores de riesgo de fraude (4.3, V72)</b>, desde el 2026-11-11: los presentes, con su observación, y la
 *       conclusión del equipo. La NIA 240 pide considerarlos al valorar los riesgos y al diseñar las respuestas.
 *   <li><b>Entendimiento de los ciclos (3.2, V70)</b>, desde el 2026-11-11: cómo funciona cada proceso y lo que mostró
 *       la prueba de recorrido.
 * </ul>
 *
 * <p>Los hallazgos llevan, desde el 2026-11-11, su impacto y si revelan una debilidad de control interno (V67).
 *
 * <p>Todo el texto pasa por el {@link Enmascarador}. Los montos van tal cual: no identifican a nadie, y sin ellos la
 * materialidad no le dice nada al modelo. Los topes de largo los pone el servicio de IA, que es el que sabe cuánto
 * entra en la ventana del modelo; acá solo se limita la cantidad de elementos.
 */
@Component
public class ContextoDelProyecto {

	static final int MAXIMO_HALLAZGOS = 5;

	/**
	 * @param datos el objeto {@code contexto} que se manda al servicio de IA, en snake_case
	 * @param fuentes lo que se consultó, en palabras, para mostrarlo en la pantalla de sugerencias
	 */
	public record Contexto(Map<String, Object> datos, List<String> fuentes) {
	}

	private final MaterialidadRepository materialidadRepository;
	private final MaterialidadEspecificaRepository materialidadEspecificaRepository;
	private final AlcanceObjetivoRepository alcanceObjetivoRepository;
	private final HallazgoRepository hallazgoRepository;
	private final MuestreoRepository muestreoRepository;
	private final MuestreoElementoRepository muestreoElementoRepository;
	private final AsuntoClaveRepository asuntoClaveRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final EvaluacionFraudeService evaluacionFraudeService;

	public ContextoDelProyecto(
			MaterialidadRepository materialidadRepository,
			MaterialidadEspecificaRepository materialidadEspecificaRepository,
			AlcanceObjetivoRepository alcanceObjetivoRepository,
			HallazgoRepository hallazgoRepository,
			MuestreoRepository muestreoRepository,
			MuestreoElementoRepository muestreoElementoRepository,
			AsuntoClaveRepository asuntoClaveRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			EvaluacionFraudeService evaluacionFraudeService) {
		this.materialidadRepository = materialidadRepository;
		this.materialidadEspecificaRepository = materialidadEspecificaRepository;
		this.alcanceObjetivoRepository = alcanceObjetivoRepository;
		this.hallazgoRepository = hallazgoRepository;
		this.muestreoRepository = muestreoRepository;
		this.muestreoElementoRepository = muestreoElementoRepository;
		this.asuntoClaveRepository = asuntoClaveRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.evaluacionFraudeService = evaluacionFraudeService;
	}

	public Contexto armar(Proyecto proyecto, List<Fase> fases, Enmascarador enmascarador, boolean paraProcedimientos) {
		Map<String, Object> datos = new LinkedHashMap<>();
		List<String> fuentes = new ArrayList<>();
		Map<String, Long> faseIdPorCodigo = new LinkedHashMap<>();
		fases.forEach(f -> faseIdPorCodigo.put(f.getCodigo(), f.getId()));

		materialidad(faseIdPorCodigo.get("4.1"), proyecto, enmascarador, datos, fuentes);
		alcance(faseIdPorCodigo.get("2.1"), enmascarador, datos, fuentes);
		hallazgos(proyecto.getId(), enmascarador, datos, fuentes);
		observaciones(fases, enmascarador, datos, fuentes);
		fraude(faseIdPorCodigo.get("4.3"), enmascarador, datos, fuentes);
		entendimientoCiclos(proyecto.getId(), enmascarador, datos, fuentes);
		if (paraProcedimientos) {
			muestreo(faseIdPorCodigo.get("4.2"), enmascarador, datos, fuentes);
			asuntosClave(faseIdPorCodigo.get("5.1"), enmascarador, datos, fuentes);
		}
		return new Contexto(datos, fuentes);
	}

	private void materialidad(Long faseId, Proyecto proyecto, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		Materialidad m = faseId == null ? null : materialidadRepository.findByFaseId(faseId).orElse(null);
		if (m == null) {
			return;
		}
		BigDecimal global = m.getValorRedondeado() != null ? m.getValorRedondeado() : m.getValorCalculado();
		BigDecimal desempeno =
				m.getValorDesempenoRedondeado() != null ? m.getValorDesempenoRedondeado() : m.getValorDesempenoCalculado();
		List<Map<String, Object>> cuentas = new ArrayList<>();
		for (MaterialidadEspecifica c : materialidadEspecificaRepository.findByMaterialidadIdOrderByOrden(m.getId())) {
			if (c.getCuenta() == null || c.getCuenta().isBlank()) {
				continue;
			}
			Map<String, Object> cuenta = new LinkedHashMap<>();
			cuenta.put("cuenta", e.enmascarar(c.getCuenta()));
			cuenta.put("saldo", c.getSaldo());
			cuentas.add(cuenta);
		}
		if (global == null && cuentas.isEmpty()) {
			return;
		}
		Map<String, Object> materialidad = new LinkedHashMap<>();
		materialidad.put("punto_referencia", e.enmascarar(m.getPuntoReferencia()));
		materialidad.put("moneda", proyecto.getMoneda() == null ? null : proyecto.getMoneda().name());
		materialidad.put("global", global);
		materialidad.put("desempeno", desempeno);
		materialidad.put("cuentas", cuentas);
		datos.put("materialidad", materialidad);
		fuentes.add(cuentas.isEmpty()
				? "Materialidad de 4.1"
				: "Materialidad de 4.1, con " + cuentas.size() + (cuentas.size() == 1 ? " cuenta" : " cuentas"));
	}

	private void alcance(Long faseId, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		AlcanceObjetivo a = faseId == null ? null : alcanceObjetivoRepository.findByFaseId(faseId).orElse(null);
		if (a == null
				|| (vacio(a.getObjetivoPrincipal())
						&& vacio(a.getObjetivosEspecificos())
						&& vacio(a.getAlcanceTrabajo())
						&& vacio(a.getEnfoqueAuditoria()))) {
			return;
		}
		Map<String, Object> alcance = new LinkedHashMap<>();
		alcance.put("objetivo_principal", e.enmascarar(a.getObjetivoPrincipal()));
		alcance.put("objetivos_especificos", e.enmascarar(a.getObjetivosEspecificos()));
		alcance.put("alcance_trabajo", e.enmascarar(a.getAlcanceTrabajo()));
		alcance.put("enfoque_auditoria", e.enmascarar(a.getEnfoqueAuditoria()));
		datos.put("alcance", alcance);
		fuentes.add("Alcance y objetivos de 2.1");
	}

	private void hallazgos(Long proyectoId, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		// Sin los rechazados (V64): no son hallazgos, son el registro de lo que no se aceptó.
		List<String> hallazgos = hallazgoRepository
				.findByProyectoIdAndEstadoNotOrderByCreadoEnDesc(proyectoId, EstadoHallazgo.RECHAZADO)
				.stream()
				.limit(MAXIMO_HALLAZGOS)
				.map(h -> e.enmascarar(resumen(h)))
				.filter(t -> !t.isBlank())
				.toList();
		if (!hallazgos.isEmpty()) {
			datos.put("hallazgos", hallazgos);
			fuentes.add(hallazgos.size() == 1 ? "1 hallazgo del proyecto" : hallazgos.size() + " hallazgos del proyecto");
		}
	}

	/**
	 * Las observaciones de las sub-fases que no están aprobadas. Una aprobada ya se resolvió: su comentario habla de
	 * algo que se corrigió, y dárselo a la IA la haría insistir en un problema que ya no existe.
	 */
	private void observaciones(List<Fase> fases, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		List<Map<String, String>> observaciones = new ArrayList<>();
		for (Fase f : fases) {
			if (f.getEstado() == EstadoFase.APROBADO || vacio(f.getComentarioObservacion())) {
				continue;
			}
			observaciones.add(Map.of(
					"subfase", f.getCodigo() + " " + f.getNombre(),
					"comentario", e.enmascarar(f.getComentarioObservacion())));
		}
		if (!observaciones.isEmpty()) {
			datos.put("observaciones", observaciones);
			fuentes.add(observaciones.size() == 1
					? "1 observación del revisor"
					: observaciones.size() + " observaciones del revisor");
		}
	}

	/**
	 * Los factores de riesgo de fraude presentes en la 4.3 (V72), con su grupo de la NIA 240 y la observación, y la
	 * conclusión. Sin evaluación guardada, o sin factores presentes ni conclusión, no va nada.
	 */
	private void fraude(Long faseId, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		if (faseId == null) {
			return;
		}
		EvaluacionFraudeResponse evaluacion = evaluacionFraudeService.obtener(faseId);
		List<EvaluacionFraudeResponse.Factor> presentes = evaluacionFraudeService.presentes(faseId);
		if (evaluacion.version() == null || (presentes.isEmpty() && vacio(evaluacion.conclusion()))) {
			return;
		}
		List<Map<String, Object>> lista = new ArrayList<>();
		for (EvaluacionFraudeResponse.Factor f : presentes) {
			Map<String, Object> factor = new LinkedHashMap<>();
			factor.put("grupo", f.grupoNombre());
			factor.put("factor", f.texto());
			factor.put("observacion", e.enmascarar(f.observacion()));
			lista.add(factor);
		}
		Map<String, Object> fraude = new LinkedHashMap<>();
		fraude.put("presentes", lista);
		fraude.put("conclusion", e.enmascarar(evaluacion.conclusion()));
		datos.put("fraude", fraude);
		fuentes.add(presentes.size() == 1
				? "1 factor de riesgo de fraude de 4.3"
				: presentes.size() + " factores de riesgo de fraude de 4.3");
	}

	/** El entendimiento de cada ciclo de la 3.2 (V70): solo los ciclos que tienen algo escrito. */
	private void entendimientoCiclos(Long proyectoId, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		List<Map<String, Object>> lista = new ArrayList<>();
		for (CicloAuditoria c : cicloAuditoriaRepository.findByProyectoIdOrderByNombreAsc(proyectoId)) {
			if (vacio(c.getNarrativaProceso()) && vacio(c.getPruebaRecorrido())) {
				continue;
			}
			Map<String, Object> ciclo = new LinkedHashMap<>();
			ciclo.put("ciclo", e.enmascarar(c.getNombre()));
			ciclo.put("narrativa_proceso", e.enmascarar(c.getNarrativaProceso()));
			ciclo.put("prueba_recorrido", e.enmascarar(c.getPruebaRecorrido()));
			lista.add(ciclo);
		}
		if (!lista.isEmpty()) {
			datos.put("entendimiento_ciclos", lista);
			fuentes.add(lista.size() == 1 ? "Entendimiento de 1 ciclo de 3.2" : "Entendimiento de " + lista.size() + " ciclos de 3.2");
		}
	}

	/** Los asuntos clave de la 5.1 (V53), con lo que ya está escrito de cada uno. */
	private void asuntosClave(Long faseId, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		List<AsuntoClave> asuntos = faseId == null ? List.of() : asuntoClaveRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId);
		if (asuntos.isEmpty()) {
			return;
		}
		List<Map<String, Object>> lista = new java.util.ArrayList<>();
		for (AsuntoClave a : asuntos) {
			Map<String, Object> asunto = new LinkedHashMap<>();
			asunto.put("titulo", e.enmascarar(a.getTitulo()));
			asunto.put("practica_empresa", e.enmascarar(a.getPracticaEmpresa()));
			asunto.put("criterio_normativo", e.enmascarar(a.getCriterioNormativo()));
			asunto.put("respuesta_auditor", e.enmascarar(a.getRespuestaAuditor()));
			lista.add(asunto);
		}
		datos.put("asuntos_clave", lista);
		fuentes.add(asuntos.size() == 1 ? "1 asunto clave de 5.1" : asuntos.size() + " asuntos clave de 5.1");
	}

	/** Desde V39 puede haber varios muestreos en 4.2, uno por población: van todos, como lista. */
	private void muestreo(Long faseId, Enmascarador e, Map<String, Object> datos, List<String> fuentes) {
		List<Muestreo> muestreos = faseId == null ? List.of() : muestreoRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId);
		if (muestreos.isEmpty()) {
			return;
		}
		List<Map<String, Object>> lista = new java.util.ArrayList<>();
		for (Muestreo m : muestreos) {
			int muestra = m.getEjecutadoEn() == null
					? 0
					: muestreoElementoRepository.findByMuestreoIdOrderByTipoDescPosicionAscIdAsc(m.getId()).size();
			Map<String, Object> muestreo = new LinkedHashMap<>();
			muestreo.put("cuenta_examinada", e.enmascarar(m.getCuentaExaminada() != null ? m.getCuentaExaminada() : m.getNombre()));
			muestreo.put("objetivo_prueba", e.enmascarar(m.getObjetivoPrueba()));
			muestreo.put("procedimiento", e.enmascarar(m.getProcedimiento()));
			muestreo.put("poblacion", e.enmascarar(m.getPoblacionProbada() != null ? m.getPoblacionProbada() : m.getPoblacionNombre()));
			muestreo.put("registros_poblacion", m.getTotalRegistrosPoblacion());
			muestreo.put("monto_poblacion", m.getTotalMontoPoblacion());
			// Integer y no int: un muestreo recién creado no tiene tamaño todavía, y `muestra == 0 ? null : muestra`
			// con un int desempaquetaba el null y daba 500 en todas las sugerencias de la 5.3 (2026-10-08).
			Integer tamano = muestra == 0 ? m.getTamanoMuestra() : Integer.valueOf(muestra);
			muestreo.put("tamano_muestra", tamano);
			lista.add(muestreo);
		}
		datos.put("muestreos", lista);
		fuentes.add(muestreos.size() == 1
				? "Muestreo de 4.2 (" + muestreos.getFirst().getNombre() + ")"
				: muestreos.size() + " muestreos de 4.2");
	}

	/**
	 * "Condición: …; criterio: …; causa: …; efecto: …", solo con lo que está escrito; desde el 2026-11-11, con el impacto
	 * y la marca de debilidad de control interno (V67) si las tiene.
	 */
	static String resumen(Hallazgo h) {
		StringJoiner partes = new StringJoiner("; ");
		agregar(partes, "Condición", h.getCondicion());
		agregar(partes, "criterio", h.getCriterio());
		agregar(partes, "causa", h.getCausa());
		agregar(partes, "efecto", h.getEfecto());
		if (h.getImpacto() != null && partes.length() > 0) {
			partes.add("impacto " + h.getImpacto().name().toLowerCase(java.util.Locale.ROOT));
		}
		if (h.isDebilidadControlInterno() && partes.length() > 0) {
			partes.add("revela una debilidad de control interno");
		}
		return partes.toString();
	}

	private static void agregar(StringJoiner partes, String rotulo, String valor) {
		if (!vacio(valor)) {
			partes.add(rotulo + ": " + valor.strip());
		}
	}

	private static boolean vacio(String valor) {
		return valor == null || valor.isBlank();
	}
}
