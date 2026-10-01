package bo.edu.ucb.saducb.modules.mpa.service;

import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResponse;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResumenResponse;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.mpa.dto.AdvertenciaFasesPrevias;
import bo.edu.ucb.saducb.modules.mpa.dto.MpaResponse;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Estado y versión final del MPA (sub-fase 5.2).
 *
 * <p><b>El MPA se bloquea al preparar la sub-fase, no al subir la versión final</b> (decisión del usuario,
 * 2026-09-16). Hasta entonces la subida marcaba {@code mpa.bloqueado} en el mismo paso, y un documento equivocado
 * —un error humano bastante probable— quedaba como "el final" sin oportunidad de corregirlo. Ahora se puede subir y
 * borrar versiones libremente mientras se trabaja, y lo que bloquea es entregarlo a revisión.
 *
 * <p>Por eso el estado <b>se deriva de la fase</b> en vez de guardarse: bloqueado mientras esté PREPARADO o
 * APROBADO, con la fecha en que se preparó. Así no puede desincronizarse, y una observación del revisor lo
 * desbloquea sola, que es justo cuando el equipo necesita poder reemplazar el documento. La tabla {@code mpa} del
 * baseline quedó sin uso.
 *
 * <p>El bloqueo lo hace cumplir {@link EvidenciaService} (para las evidencias {@code MPA_FINAL}), no este servicio:
 * así rige también para quien suba o borre por {@code /evidencias}.
 */
@Service
public class MpaService {

	/** Cuántas sub-fases se nombran en el mensaje antes de pasar a contarlas. */
	private static final int MAXIMO_NOMBRADAS = 3;

	private final FaseService faseService;
	private final EvidenciaService evidenciaService;

	public MpaService(FaseService faseService, EvidenciaService evidenciaService) {
		this.faseService = faseService;
		this.evidenciaService = evidenciaService;
	}

	/**
	 * El estado del MPA, con la advertencia de sub-fases anteriores sin empezar si las hay.
	 *
	 * <p>La advertencia viaja acá, y no en un endpoint aparte, porque la pantalla del MPA ya pide este estado al
	 * cargar: así la tiene <b>antes</b> de subir nada, sin una llamada de más. Y como la subida devuelve este mismo
	 * objeto, el aviso vuelve a aparecer después, para quien haya entrado directo a subir el archivo.
	 */
	@Transactional(readOnly = true)
	public MpaResponse obtenerEstado(Long faseId) {
		FaseResponse fase = faseService.obtener(faseId);
		// Bloqueado desde que se prepara: "en proceso" (V41) es justamente cuando se está trabajando en él.
		boolean bloqueado = fase.estado() == EstadoFase.PREPARADO
				|| fase.estado() == EstadoFase.REVISADO
				|| fase.estado() == EstadoFase.APROBADO;
		return new MpaResponse(bloqueado, bloqueado ? fase.preparadoEn() : null, advertencia(faseId));
	}

	@Transactional
	public MpaResponse subirFinal(Long faseId, MultipartFile archivo, Long usuarioId) {
		evidenciaService.subir(archivo, faseId, ContextoEvidencia.MPA_FINAL, null, null, usuarioId);
		return obtenerEstado(faseId);
	}

	/**
	 * El aviso, o {@code null} si no hay nada que avisar. No bloquea la subida: ver
	 * {@link AdvertenciaFasesPrevias} para por qué es una advertencia y no una regla.
	 */
	private AdvertenciaFasesPrevias advertencia(Long faseId) {
		List<FaseResumenResponse> pendientes = faseService.previasPorIniciar(faseId);
		if (pendientes.isEmpty()) {
			return null;
		}
		return new AdvertenciaFasesPrevias(mensaje(pendientes), pendientes);
	}

	/**
	 * El mensaje, ya armado, para mostrar tal cual. Nombrar las sub-fases sirve —dice exactamente dónde ir— pero
	 * nombrarlas todas no: con un proyecto recién creado son diez y el aviso se vuelve una lista ilegible que nadie
	 * termina de leer. Hasta tres se nombran; de ahí en adelante manda el número, y el detalle completo va en
	 * {@code fases} para que la pantalla lo despliegue si quiere.
	 */
	private String mensaje(List<FaseResumenResponse> pendientes) {
		String cierre = " El MPA resume el trabajo de planificación: conviene revisarlas antes de subir la versión final.";
		if (pendientes.size() == 1) {
			FaseResumenResponse unica = pendientes.get(0);
			return "La sub-fase %s %s sigue en «Por iniciar». El MPA resume el trabajo de planificación: conviene revisarla antes de subir la versión final."
					.formatted(unica.codigo(), unica.nombre());
		}
		if (pendientes.size() <= MAXIMO_NOMBRADAS) {
			return "Las sub-fases %s siguen en «Por iniciar».%s".formatted(enumerar(pendientes), cierre);
		}
		return "%d sub-fases anteriores siguen en «Por iniciar», entre ellas %s.%s"
				.formatted(pendientes.size(), enumerar(pendientes.subList(0, MAXIMO_NOMBRADAS)), cierre);
	}

	/** "1.2 Naturaleza de la entidad, 3.1 Cuestionarios de control interno y 4.2 Muestreo de auditoría". */
	private String enumerar(List<FaseResumenResponse> fases) {
		List<String> nombres = fases.stream().map(f -> f.codigo() + " " + f.nombre()).toList();
		if (nombres.size() == 1) {
			return nombres.get(0);
		}
		String ultima = nombres.get(nombres.size() - 1);
		return nombres.subList(0, nombres.size() - 1).stream().collect(Collectors.joining(", ")) + " y " + ultima;
	}
}
