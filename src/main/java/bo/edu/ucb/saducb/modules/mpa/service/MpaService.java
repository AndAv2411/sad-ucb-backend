package bo.edu.ucb.saducb.modules.mpa.service;

import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResponse;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.mpa.dto.MpaResponse;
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

	private final FaseService faseService;
	private final EvidenciaService evidenciaService;

	public MpaService(FaseService faseService, EvidenciaService evidenciaService) {
		this.faseService = faseService;
		this.evidenciaService = evidenciaService;
	}

	@Transactional(readOnly = true)
	public MpaResponse obtenerEstado(Long faseId) {
		FaseResponse fase = faseService.obtener(faseId);
		boolean bloqueado = fase.estado() == EstadoFase.PREPARADO || fase.estado() == EstadoFase.APROBADO;
		return bloqueado ? new MpaResponse(true, fase.preparadoEn()) : MpaResponse.vacio();
	}

	@Transactional
	public MpaResponse subirFinal(Long faseId, MultipartFile archivo, Long usuarioId) {
		evidenciaService.subir(archivo, faseId, ContextoEvidencia.MPA_FINAL, null, null, usuarioId);
		return obtenerEstado(faseId);
	}
}
