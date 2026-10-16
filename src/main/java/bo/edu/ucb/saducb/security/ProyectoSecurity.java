package bo.edu.ucb.saducb.security;

import bo.edu.ucb.saducb.modules.asunto.entity.AsuntoClave;
import bo.edu.ucb.saducb.modules.asunto.repository.AsuntoClaveRepository;
import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoRepository;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.repository.HallazgoRepository;
import bo.edu.ucb.saducb.modules.invitacion.entity.InvitacionProyecto;
import bo.edu.ucb.saducb.modules.invitacion.repository.InvitacionProyectoRepository;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.programa.entity.ProcedimientoAuditoria;
import bo.edu.ucb.saducb.modules.programa.repository.ProcedimientoAuditoriaRepository;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioSeccion;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioSeccionRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Permisos por proyecto. El rol NO es global: sale de {@code proyecto_miembro.rol}, así que alguien
 * puede ser SENIOR en un proyecto y GERENTE en otro.
 *
 * <p><b>El ADMINISTRADOR entra a cualquier proyecto, pero solo a mirar.</b> Administrar el sistema
 * no es lo mismo que firmar trabajo de auditoría: el sistema le exige a sus usuarios que quien
 * prepara no apruebe, y sería incoherente que el administrador se saltee esa regla en todos los
 * proyectos a la vez. Si tiene que trabajar en uno, que lo inviten como miembro — y que quede
 * registrado. La única excepción está escrita a la vista en {@code ProyectoController.eliminar}.
 */
@Component("proyectoSecurity")
public class ProyectoSecurity {

	private final ProyectoMembresiaCache proyectoMembresiaCache;
	private final FaseRepository faseRepository;
	private final EvidenciaRepository evidenciaRepository;
	private final RiesgoRepository riesgoRepository;
	private final ProcedimientoAuditoriaRepository procedimientoAuditoriaRepository;
	private final HallazgoRepository hallazgoRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final InvitacionProyectoRepository invitacionProyectoRepository;
	private final MuestreoRepository muestreoRepository;
	private final PreguntaCuestionarioRepository preguntaCuestionarioRepository;
	private final AsuntoClaveRepository asuntoClaveRepository;
	private final CuestionarioSeccionRepository cuestionarioSeccionRepository;

	public ProyectoSecurity(
			ProyectoMembresiaCache proyectoMembresiaCache,
			FaseRepository faseRepository,
			EvidenciaRepository evidenciaRepository,
			RiesgoRepository riesgoRepository,
			ProcedimientoAuditoriaRepository procedimientoAuditoriaRepository,
			HallazgoRepository hallazgoRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			InvitacionProyectoRepository invitacionProyectoRepository,
			MuestreoRepository muestreoRepository,
			PreguntaCuestionarioRepository preguntaCuestionarioRepository,
			AsuntoClaveRepository asuntoClaveRepository,
			CuestionarioSeccionRepository cuestionarioSeccionRepository) {
		this.proyectoMembresiaCache = proyectoMembresiaCache;
		this.faseRepository = faseRepository;
		this.evidenciaRepository = evidenciaRepository;
		this.riesgoRepository = riesgoRepository;
		this.procedimientoAuditoriaRepository = procedimientoAuditoriaRepository;
		this.hallazgoRepository = hallazgoRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.invitacionProyectoRepository = invitacionProyectoRepository;
		this.muestreoRepository = muestreoRepository;
		this.preguntaCuestionarioRepository = preguntaCuestionarioRepository;
		this.asuntoClaveRepository = asuntoClaveRepository;
		this.cuestionarioSeccionRepository = cuestionarioSeccionRepository;
	}

	public boolean esMiembro(Long proyectoId, Authentication authentication) {
		return bypassDeLectura(authentication) || rolDe(proyectoId, authentication).isPresent();
	}

	/** Gerente, supervisor o socio: revisan y deshacen la revisión (el socio, desde el 2026-09-30). */
	public boolean puedeRevisar(Long proyectoId, Authentication authentication) {
		return bypassDeLectura(authentication)
				|| rolDe(proyectoId, authentication).map(RolProyecto::puedeRevisar).orElse(false);
	}

	/** El SOCIO del proyecto (V37): aprueba lo revisado. */
	public boolean esSocio(Long proyectoId, Authentication authentication) {
		return bypassDeLectura(authentication) || rolDe(proyectoId, authentication).map(RolProyecto::esSocio).orElse(false);
	}

	/** Revisores o socio (V37): observan, recuerdan pendientes, evalúan, cambian roles, borran el proyecto. */
	public boolean esDireccion(Long proyectoId, Authentication authentication) {
		return bypassDeLectura(authentication)
				|| rolDe(proyectoId, authentication).map(RolProyecto::esDireccion).orElse(false);
	}

	public boolean esOperativo(Long proyectoId, Authentication authentication) {
		return bypassDeLectura(authentication)
				|| rolDe(proyectoId, authentication).map(RolProyecto::esOperativo).orElse(false);
	}

	public boolean esMiembroDeFase(Long faseId, Authentication authentication) {
		return proyectoIdDeFase(faseId).map(proyectoId -> esMiembro(proyectoId, authentication)).orElse(false);
	}

	/** Revisar o deshacer una revisión: gerente, supervisor o socio de la fase. */
	public boolean puedeRevisarFase(Long faseId, Authentication authentication) {
		return proyectoIdDeFase(faseId).map(proyectoId -> puedeRevisar(proyectoId, authentication)).orElse(false);
	}

	public boolean esSocioDeFase(Long faseId, Authentication authentication) {
		return proyectoIdDeFase(faseId).map(proyectoId -> esSocio(proyectoId, authentication)).orElse(false);
	}

	public boolean esDireccionDeFase(Long faseId, Authentication authentication) {
		return proyectoIdDeFase(faseId).map(proyectoId -> esDireccion(proyectoId, authentication)).orElse(false);
	}

	public boolean esOperativoDeFase(Long faseId, Authentication authentication) {
		return proyectoIdDeFase(faseId).map(proyectoId -> esOperativo(proyectoId, authentication)).orElse(false);
	}

	public boolean esMiembroDeEvidencia(Long evidenciaId, Authentication authentication) {
		return evidenciaRepository
				.findById(evidenciaId)
				.map(Evidencia::getProyectoId)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	/**
	 * Quien subió la evidencia, y nadie más (pedido del usuario, 2026-09-22): antes bastaba con ser miembro del
	 * proyecto, y cualquier SENIOR o JUNIOR podía borrar lo que hubiera subido otro. Sin bypass de lectura —esto
	 * nunca se evalúa en un GET— y sin excepción para GERENTE/SUPERVISOR/ADMINISTRADOR: ninguno se pidió, y el
	 * borrado ya es lógico (V28), así que un archivo mal subido no queda atrapado para siempre si hiciera falta
	 * revisarlo por otra vía.
	 */
	public boolean esAutorDeEvidencia(Long evidenciaId, Authentication authentication) {
		if (!(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
			return false;
		}
		return evidenciaRepository
				.findById(evidenciaId)
				.map(Evidencia::getSubidoPor)
				.map(subidoPor -> subidoPor.equals(userDetails.getUsuario().getId()))
				.orElse(false);
	}

	/** Como esMiembroDeRiesgo: un procedimiento inexistente da false (403), igual que uno ajeno. */
	/** Como esMiembroDeProcedimiento: un muestreo inexistente da false (403), igual que uno ajeno (V39). */
	public boolean esMiembroDeMuestreo(Long muestreoId, Authentication authentication) {
		return muestreoRepository
				.findById(muestreoId)
				.map(Muestreo::getFaseId)
				.flatMap(this::proyectoIdDeFase)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	/** Una pregunta del cuestionario de la 3.1 (V48). Inexistente da false (403), como una ajena. */
	public boolean esMiembroDePregunta(Long preguntaId, Authentication authentication) {
		return proyectoIdDePregunta(preguntaId).map(proyectoId -> esMiembro(proyectoId, authentication)).orElse(false);
	}

	/** Una sección del cuestionario de la 3.1 (V61): cualquier miembro, como las preguntas. */
	public boolean esMiembroDeSeccion(Long seccionId, Authentication authentication) {
		return cuestionarioSeccionRepository.findById(seccionId)
				.map(CuestionarioSeccion::getFaseId)
				.flatMap(this::proyectoIdDeFase)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	/** Aprobar o rechazar una pregunta: gerente, supervisor o socio (V48). */
	public boolean puedeRevisarPregunta(Long preguntaId, Authentication authentication) {
		return proyectoIdDePregunta(preguntaId).map(proyectoId -> puedeRevisar(proyectoId, authentication)).orElse(false);
	}

	private Optional<Long> proyectoIdDePregunta(Long preguntaId) {
		return preguntaCuestionarioRepository.findById(preguntaId)
				.map(PreguntaCuestionario::getFaseId)
				.flatMap(this::proyectoIdDeFase);
	}

	/** Un asunto clave de la 5.1 (V53). Inexistente da false (403), como uno ajeno. */
	public boolean esMiembroDeAsuntoClave(Long asuntoId, Authentication authentication) {
		return asuntoClaveRepository
				.findById(asuntoId)
				.map(AsuntoClave::getFaseId)
				.flatMap(this::proyectoIdDeFase)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	public boolean esMiembroDeProcedimiento(Long procedimientoId, Authentication authentication) {
		return procedimientoAuditoriaRepository
				.findById(procedimientoId)
				.map(ProcedimientoAuditoria::getFaseId)
				.flatMap(this::proyectoIdDeFase)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	public boolean esMiembroDeRiesgo(Long riesgoId, Authentication authentication) {
		return riesgoRepository
				.findById(riesgoId)
				.map(Riesgo::getFaseId)
				.flatMap(this::proyectoIdDeFase)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	/** Aceptar o rechazar un hallazgo (V64): gerente, supervisor o socio de su proyecto. */
	public boolean puedeRevisarHallazgo(Long hallazgoId, Authentication authentication) {
		return hallazgoRepository
				.findById(hallazgoId)
				.map(Hallazgo::getProyectoId)
				.map(proyectoId -> puedeRevisar(proyectoId, authentication))
				.orElse(false);
	}

	public boolean esMiembroDeHallazgo(Long hallazgoId, Authentication authentication) {
		return hallazgoRepository
				.findById(hallazgoId)
				.map(Hallazgo::getProyectoId)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	public boolean esMiembroDeCiclo(Long cicloId, Authentication authentication) {
		return cicloAuditoriaRepository
				.findById(cicloId)
				.map(CicloAuditoria::getProyectoId)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	public boolean esMiembroDeInvitacion(Long invitacionId, Authentication authentication) {
		return invitacionProyectoRepository
				.findById(invitacionId)
				.map(InvitacionProyecto::getProyectoId)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
				.orElse(false);
	}

	public boolean esInvitado(Long invitacionId, Authentication authentication) {
		if (bypassDeLectura(authentication)) {
			return true;
		}
		if (!(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
			return false;
		}
		return invitacionProyectoRepository
				.findById(invitacionId)
				.map(InvitacionProyecto::getUsuarioInvitadoId)
				.map(usuarioInvitadoId -> usuarioInvitadoId.equals(userDetails.getUsuario().getId()))
				.orElse(false);
	}

	private Optional<Long> proyectoIdDeFase(Long faseId) {
		return faseRepository.findById(faseId).map(Fase::getProyectoId);
	}

	private Optional<RolProyecto> rolDe(Long proyectoId, Authentication authentication) {
		if (!(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
			return Optional.empty();
		}
		return proyectoMembresiaCache.rolDe(proyectoId, userDetails.getUsuario().getId());
	}

	/**
	 * El pase libre del ADMINISTRADOR sobre un proyecto ajeno, acotado a <b>solo lectura</b>.
	 *
	 * <p>La regla vive acá y no repartida por decenas de {@code @PreAuthorize} a propósito: varios
	 * controladores anotan la clase entera, cubriendo lecturas y escrituras juntas, y separarlas una
	 * por una dejaría el criterio disperso y sin cubrir los endpoints que se escriban después. Acá
	 * vale también para los futuros, sin que nadie tenga que acordarse.
	 *
	 * <p>Se apoya en el verbo HTTP porque es lo que distingue mirar de modificar en esta API — todo
	 * lo que cambia estado es POST, PUT, PATCH o DELETE. Si alguna vez apareciera un GET que escribe,
	 * se saltearía este control sin avisar: ese endpoint estaría mal antes que esta regla.
	 */
	private boolean bypassDeLectura(Authentication authentication) {
		return esAdministrador(authentication) && esPeticionDeLectura();
	}

	private boolean esAdministrador(Authentication authentication) {
		return authentication.getPrincipal() instanceof CustomUserDetails userDetails
				&& userDetails.getUsuario().getRolSistema() == RolSistema.ADMINISTRADOR;
	}

	/**
	 * Fuera de una petición HTTP (una tarea programada, un test unitario suelto) no hay verbo que
	 * mirar, y entonces <b>no</b> se concede el pase: ante la duda, el lado seguro es el que no
	 * otorga permisos.
	 */
	private boolean esPeticionDeLectura() {
		if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos)) {
			return false;
		}
		String metodo = atributos.getRequest().getMethod();
		return "GET".equals(metodo) || "HEAD".equals(metodo);
	}
}
