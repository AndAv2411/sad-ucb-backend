package bo.edu.ucb.saducb.modules.hallazgo.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.EvidenciaNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.HallazgoNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.HallazgoRechazadoException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.hallazgo.dto.ArchivoHallazgoResponse;
import bo.edu.ucb.saducb.modules.hallazgo.entity.EstadoHallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.HallazgoEvidencia;
import bo.edu.ucb.saducb.modules.hallazgo.repository.HallazgoEvidenciaRepository;
import bo.edu.ucb.saducb.modules.hallazgo.repository.HallazgoRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Los archivos de los hallazgos (V65, pedido P6 de la presentación del 2026-10-13).
 *
 * <ul>
 *   <li>Se <b>sube</b> uno nuevo (evidencia {@code HALLAZGO}, sin sub-fase ni versiones) o se <b>vincula</b> uno ya subido
 *       en cualquier sub-fase del mismo proyecto, que sigue siendo de su sub-fase. Un archivo de otro hallazgo no se
 *       vincula.
 *   <li>El vínculo apunta a una versión; se muestra la <b>vigente de su cadena</b>: si después se subió una versión
 *       nueva, esa; si se borró la vigente, la anterior; si no queda ninguna, el archivo deja de aparecer.
 *   <li>Cualquier miembro agrega y quita (el hallazgo es del equipo). Quitar uno subido al hallazgo lo borra (lógico);
 *       uno vinculado solo se desvincula. Borrar el hallazgo borra los suyos.
 *   <li>En un hallazgo <b>rechazado</b> no se agrega ni se quita nada: es parte del registro. En uno aceptado sí, y no
 *       vuelve a pendiente: los archivos respaldan el hallazgo, no cambian lo que dice.
 * </ul>
 */
@Service
public class HallazgoArchivoService {

	private final HallazgoRepository hallazgoRepository;
	private final HallazgoEvidenciaRepository vinculoRepository;
	private final EvidenciaRepository evidenciaRepository;
	private final EvidenciaService evidenciaService;
	private final FaseRepository faseRepository;
	private final ActividadProyectoService actividadService;

	public HallazgoArchivoService(
			HallazgoRepository hallazgoRepository,
			HallazgoEvidenciaRepository vinculoRepository,
			EvidenciaRepository evidenciaRepository,
			EvidenciaService evidenciaService,
			FaseRepository faseRepository,
			ActividadProyectoService actividadService) {
		this.hallazgoRepository = hallazgoRepository;
		this.vinculoRepository = vinculoRepository;
		this.evidenciaRepository = evidenciaRepository;
		this.evidenciaService = evidenciaService;
		this.faseRepository = faseRepository;
		this.actividadService = actividadService;
	}

	/** Los archivos vigentes de cada hallazgo, en el orden en que se agregaron, sin repetir. */
	@Transactional(readOnly = true)
	public Map<Long, List<ArchivoHallazgoResponse>> archivosDe(Collection<Long> hallazgoIds) {
		if (hallazgoIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, List<Evidencia>> porHallazgo = new LinkedHashMap<>();
		for (HallazgoEvidencia v : vinculoRepository.findByHallazgoIdInOrderByVinculadoEnAsc(hallazgoIds)) {
			resolver(v.getEvidenciaId()).ifPresent(e -> {
				List<Evidencia> lista = porHallazgo.computeIfAbsent(v.getHallazgoId(), k -> new ArrayList<>());
				if (lista.stream().noneMatch(x -> x.getId().equals(e.getId()))) {
					lista.add(e);
				}
			});
		}
		Map<Long, String> codigos = codigosDeFase(porHallazgo.values().stream().flatMap(List::stream).toList());
		Map<Long, List<ArchivoHallazgoResponse>> respuesta = new HashMap<>();
		porHallazgo.forEach((id, lista) -> respuesta.put(id, lista.stream().map(e -> respuesta(e, codigos)).toList()));
		return respuesta;
	}

	@Transactional
	public List<ArchivoHallazgoResponse> subir(Long hallazgoId, MultipartFile archivo) {
		Hallazgo h = editable(hallazgoId, "agregarle archivos");
		Long usuarioId = usuarioAutenticado();
		Evidencia e = evidenciaService.subirParaHallazgo(archivo, h.getProyectoId(), usuarioId);
		vincularFila(h.getId(), e.getId(), usuarioId);
		actividadService.registrar(h.getProyectoId(), null, TipoActividad.HALLAZGO_ARCHIVO_AGREGADO,
				"condicion", h.getCondicion(), "nombre", e.getNombreArchivo());
		return archivosDe(List.of(h.getId())).getOrDefault(h.getId(), List.of());
	}

	@Transactional
	public List<ArchivoHallazgoResponse> vincular(Long hallazgoId, Long evidenciaId) {
		Hallazgo h = editable(hallazgoId, "agregarle archivos");
		Evidencia e = evidenciaRepository.findByIdAndEliminadoEnIsNull(evidenciaId)
				.orElseThrow(() -> new EvidenciaNoEncontradaException(evidenciaId));
		if (!e.getProyectoId().equals(h.getProyectoId())) {
			throw new CampoInvalidoException("evidenciaId", "el archivo no es de este proyecto");
		}
		if (e.getContexto() == ContextoEvidencia.HALLAZGO) {
			throw new CampoInvalidoException("evidenciaId", "es un archivo de otro hallazgo");
		}
		Evidencia vigente = resolver(e.getId()).orElse(e);
		boolean yaEsta = vinculoRepository.findByHallazgoIdOrderByVinculadoEnAsc(h.getId()).stream()
				.map(v -> resolver(v.getEvidenciaId()))
				.flatMap(Optional::stream)
				.anyMatch(x -> x.getId().equals(vigente.getId()));
		if (!yaEsta) {
			vincularFila(h.getId(), vigente.getId(), usuarioAutenticado());
			actividadService.registrar(h.getProyectoId(), null, TipoActividad.HALLAZGO_ARCHIVO_AGREGADO,
					"condicion", h.getCondicion(), "nombre", vigente.getNombreArchivo(),
					"fase", codigosDeFase(List.of(vigente)).get(vigente.getFaseId()));
		}
		return archivosDe(List.of(h.getId())).getOrDefault(h.getId(), List.of());
	}

	/** {@code evidenciaId}: el vigente que se ve en el hallazgo (el vínculo puede apuntar a una versión anterior). */
	@Transactional
	public void quitar(Long hallazgoId, Long evidenciaId) {
		Hallazgo h = editable(hallazgoId, "quitarle archivos");
		Long usuarioId = usuarioAutenticado();
		boolean quitado = false;
		for (HallazgoEvidencia v : vinculoRepository.findByHallazgoIdOrderByVinculadoEnAsc(h.getId())) {
			Optional<Evidencia> vigente = resolver(v.getEvidenciaId());
			if (vigente.isEmpty() || !vigente.get().getId().equals(evidenciaId)) {
				continue;
			}
			vinculoRepository.delete(v);
			evidenciaService.eliminarDeHallazgo(vigente.get(), usuarioId);
			if (!quitado) {
				actividadService.registrar(h.getProyectoId(), null, TipoActividad.HALLAZGO_ARCHIVO_QUITADO,
						"condicion", h.getCondicion(), "nombre", vigente.get().getNombreArchivo());
			}
			quitado = true;
		}
		if (!quitado) {
			throw new EvidenciaNoEncontradaException(evidenciaId);
		}
	}

	/** Al borrar el hallazgo: los subidos a él se borran; los vínculos caen con la fila (ON DELETE CASCADE). */
	@Transactional
	public void alBorrar(Hallazgo h) {
		Long usuarioId = usuarioAutenticado();
		for (HallazgoEvidencia v : vinculoRepository.findByHallazgoIdOrderByVinculadoEnAsc(h.getId())) {
			resolver(v.getEvidenciaId()).ifPresent(e -> evidenciaService.eliminarDeHallazgo(e, usuarioId));
		}
	}

	/**
	 * La versión vigente de la cadena a la que pertenece {@code evidenciaId} (V38): hacia adelante por las sucesoras no
	 * borradas; si la que queda está borrada (se borró la vigente), un paso atrás, que volvió a ser la vigente, y otra
	 * vez hacia adelante. Vacío si de la cadena no queda nada.
	 */
	Optional<Evidencia> resolver(Long evidenciaId) {
		Evidencia actual = evidenciaRepository.findById(evidenciaId).orElse(null);
		for (int i = 0; actual != null && i < 1000; i++) {
			Optional<Evidencia> sucesora = evidenciaRepository.findByAnteriorIdAndEliminadoEnIsNull(actual.getId());
			if (sucesora.isPresent()) {
				actual = sucesora.get();
				continue;
			}
			if (actual.getEliminadoEn() == null) {
				return Optional.of(actual);
			}
			actual = actual.getAnteriorId() == null ? null : evidenciaRepository.findById(actual.getAnteriorId()).orElse(null);
		}
		return Optional.empty();
	}

	private void vincularFila(Long hallazgoId, Long evidenciaId, Long usuarioId) {
		HallazgoEvidencia v = new HallazgoEvidencia();
		v.setHallazgoId(hallazgoId);
		v.setEvidenciaId(evidenciaId);
		v.setVinculadoPor(usuarioId);
		vinculoRepository.save(v);
	}

	private Hallazgo editable(Long hallazgoId, String accion) {
		Hallazgo h = hallazgoRepository.findById(hallazgoId).orElseThrow(() -> new HallazgoNoEncontradoException(hallazgoId));
		if (h.getEstado() == EstadoHallazgo.RECHAZADO) {
			throw new HallazgoRechazadoException(accion);
		}
		return h;
	}

	private Map<Long, String> codigosDeFase(List<Evidencia> evidencias) {
		List<Long> ids = evidencias.stream().map(Evidencia::getFaseId).filter(Objects::nonNull).distinct().toList();
		if (ids.isEmpty()) {
			return Map.of();
		}
		return faseRepository.findAllById(ids).stream().collect(Collectors.toMap(Fase::getId, Fase::getCodigo));
	}

	private static ArchivoHallazgoResponse respuesta(Evidencia e, Map<Long, String> codigos) {
		return new ArchivoHallazgoResponse(
				e.getId(),
				e.getNombreArchivo(),
				e.getTipoMime(),
				e.getTamanoBytes(),
				e.getFaseId(),
				e.getFaseId() == null ? null : codigos.get(e.getFaseId()),
				e.getContexto() == ContextoEvidencia.HALLAZGO,
				e.getSubidoPor(),
				e.getSubidoEn());
	}

	private static Long usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario().getId();
		}
		throw new AccessDeniedException("Sin sesión");
	}
}
