package bo.edu.ucb.saducb.modules.invitacion.service;

import bo.edu.ucb.saducb.common.exception.InvitacionNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.InvitacionYaExisteException;
import bo.edu.ucb.saducb.common.exception.InvitacionYaRespondidaException;
import bo.edu.ucb.saducb.common.exception.MiembroYaExisteException;
import bo.edu.ucb.saducb.common.exception.ProyectoNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoPorEmailException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.invitacion.dto.InvitacionRequest;
import bo.edu.ucb.saducb.modules.invitacion.dto.InvitacionResponse;
import bo.edu.ucb.saducb.modules.invitacion.entity.EstadoInvitacion;
import bo.edu.ucb.saducb.modules.invitacion.entity.InvitacionProyecto;
import bo.edu.ucb.saducb.modules.invitacion.repository.InvitacionProyectoRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.proyecto.service.ReglasDeMiembros;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.ProyectoMembresiaCache;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitacionService {

	private final InvitacionProyectoRepository invitacionProyectoRepository;
	private final ProyectoRepository proyectoRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final UsuarioRepository usuarioRepository;
	private final NotificacionService notificacionService;
	private final ProyectoMembresiaCache proyectoMembresiaCache;
	private final ActividadProyectoService actividadService;

	public InvitacionService(
			InvitacionProyectoRepository invitacionProyectoRepository,
			ProyectoRepository proyectoRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			UsuarioRepository usuarioRepository,
			NotificacionService notificacionService,
			ProyectoMembresiaCache proyectoMembresiaCache,
			ActividadProyectoService actividadService) {
		this.invitacionProyectoRepository = invitacionProyectoRepository;
		this.proyectoRepository = proyectoRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.usuarioRepository = usuarioRepository;
		this.notificacionService = notificacionService;
		this.proyectoMembresiaCache = proyectoMembresiaCache;
		this.actividadService = actividadService;
	}

	@Transactional
	public InvitacionResponse crear(Long proyectoId, InvitacionRequest request, Long invitadoPorId) {
		Proyecto proyecto =
				proyectoRepository.findById(proyectoId).orElseThrow(() -> new ProyectoNoEncontradoException(proyectoId));
		Usuario invitado = usuarioRepository
				.findByEmail(request.email())
				.orElseThrow(() -> new UsuarioNoEncontradoPorEmailException(request.email()));

		if (proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(proyectoId, invitado.getId())) {
			throw new MiembroYaExisteException(invitado.getId(), proyectoId);
		}
		// La misma regla que agregar un miembro (revisión del 2026-11-29): si no, invitar a una segunda cuenta como SOCIO
		// y aceptar desde ella era la misma escalada con un clic más.
		ReglasDeMiembros.validarRolOtorgable(
				proyectoMiembroRepository.findByProyectoId(proyectoId), invitadoPorId, request.rol());
		if (invitacionProyectoRepository.existsByProyectoIdAndUsuarioInvitadoIdAndEstado(
				proyectoId, invitado.getId(), EstadoInvitacion.PENDIENTE)) {
			throw new InvitacionYaExisteException(invitado.getId(), proyectoId);
		}

		InvitacionProyecto invitacion = new InvitacionProyecto();
		invitacion.setProyectoId(proyectoId);
		invitacion.setInvitadoPor(invitadoPorId);
		invitacion.setUsuarioInvitadoId(invitado.getId());
		invitacion.setRolPropuesto(request.rol());
		invitacion = invitacionProyectoRepository.save(invitacion);
		// El nombre del invitado, no su correo.
		actividadService.registrar(proyectoId, null, TipoActividad.INVITACION_ENVIADA,
				"nombre", invitado.getNombre(), "rol", request.rol().name());

		Usuario invitadoPor = usuarioRepository.findById(invitadoPorId).orElseThrow();
		notificacionService.notificar(
				invitado.getId(),
				proyectoId,
				null,
				invitadoPor.getNombre() + " te invitó a unirte a \"" + proyecto.getNombre() + "\" como "
						+ request.rol().etiqueta());

		return InvitacionResponse.desde(invitacion, proyecto.getNombre(), invitadoPor.getNombre(), invitado.getNombre(), invitado.getEmail());
	}

	public List<InvitacionResponse> listarPorProyecto(Long proyectoId) {
		Proyecto proyecto =
				proyectoRepository.findById(proyectoId).orElseThrow(() -> new ProyectoNoEncontradoException(proyectoId));
		return invitacionProyectoRepository.findByProyectoIdOrderByCreadoEnDesc(proyectoId).stream()
				.map(inv -> enriquecer(inv, proyecto))
				.toList();
	}

	public List<InvitacionResponse> listarPropiasPendientes(Long usuarioId) {
		return invitacionProyectoRepository
				.findByUsuarioInvitadoIdAndEstadoOrderByCreadoEnDesc(usuarioId, EstadoInvitacion.PENDIENTE)
				.stream()
				.map(inv -> enriquecer(inv, proyectoRepository.findById(inv.getProyectoId()).orElseThrow()))
				.toList();
	}

	@Transactional
	public InvitacionResponse aceptar(Long invitacionId, Long usuarioId) {
		InvitacionProyecto invitacion = obtenerPropia(invitacionId, usuarioId);
		validarPendiente(invitacion);

		invitacion.setEstado(EstadoInvitacion.ACEPTADA);
		invitacion.setRespondidoEn(OffsetDateTime.now());

		if (!proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(invitacion.getProyectoId(), usuarioId)) {
			proyectoMiembroRepository.save(
					new ProyectoMiembro(invitacion.getProyectoId(), usuarioId, invitacion.getRolPropuesto()));
			// Quien abre el aviso de la invitación ya consultó el proyecto (y cacheó "no es miembro"): sin
			// esto, recién aceptada recibe 403 durante un minuto.
			proyectoMembresiaCache.invalidar(invitacion.getProyectoId(), usuarioId);
		}
		actividadService.registrar(invitacion.getProyectoId(), null, TipoActividad.INVITACION_ACEPTADA,
				"rol", invitacion.getRolPropuesto().name());

		return enriquecer(invitacion, proyectoRepository.findById(invitacion.getProyectoId()).orElseThrow());
	}

	@Transactional
	public void cancelar(Long invitacionId) {
		InvitacionProyecto invitacion = invitacionProyectoRepository
				.findById(invitacionId)
				.orElseThrow(() -> new InvitacionNoEncontradaException(invitacionId));
		validarPendiente(invitacion);
		actividadService.registrar(invitacion.getProyectoId(), null, TipoActividad.INVITACION_CANCELADA,
				"nombre", usuarioRepository.findById(invitacion.getUsuarioInvitadoId()).map(Usuario::getNombre).orElse(null),
				"rol", invitacion.getRolPropuesto().name());
		invitacionProyectoRepository.delete(invitacion);
	}

	@Transactional
	public InvitacionResponse rechazar(Long invitacionId, Long usuarioId) {
		InvitacionProyecto invitacion = obtenerPropia(invitacionId, usuarioId);
		validarPendiente(invitacion);

		invitacion.setEstado(EstadoInvitacion.RECHAZADA);
		invitacion.setRespondidoEn(OffsetDateTime.now());
		actividadService.registrar(invitacion.getProyectoId(), null, TipoActividad.INVITACION_RECHAZADA,
				"rol", invitacion.getRolPropuesto().name());

		return enriquecer(invitacion, proyectoRepository.findById(invitacion.getProyectoId()).orElseThrow());
	}

	private InvitacionProyecto obtenerPropia(Long invitacionId, Long usuarioId) {
		return invitacionProyectoRepository
				.findById(invitacionId)
				.filter(inv -> inv.getUsuarioInvitadoId().equals(usuarioId))
				.orElseThrow(() -> new InvitacionNoEncontradaException(invitacionId));
	}

	private void validarPendiente(InvitacionProyecto invitacion) {
		if (invitacion.getEstado() != EstadoInvitacion.PENDIENTE) {
			throw new InvitacionYaRespondidaException(invitacion.getId(), invitacion.getEstado());
		}
	}

	private InvitacionResponse enriquecer(InvitacionProyecto invitacion, Proyecto proyecto) {
		Usuario invitadoPor = usuarioRepository.findById(invitacion.getInvitadoPor()).orElseThrow();
		Usuario invitado = usuarioRepository.findById(invitacion.getUsuarioInvitadoId()).orElseThrow();
		return InvitacionResponse.desde(
				invitacion, proyecto.getNombre(), invitadoPor.getNombre(), invitado.getNombre(), invitado.getEmail());
	}
}
