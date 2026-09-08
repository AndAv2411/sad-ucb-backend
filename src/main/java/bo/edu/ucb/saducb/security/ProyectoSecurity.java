package bo.edu.ucb.saducb.security;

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
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("proyectoSecurity")
public class ProyectoSecurity {

	private final ProyectoMembresiaCache proyectoMembresiaCache;
	private final FaseRepository faseRepository;
	private final EvidenciaRepository evidenciaRepository;
	private final RiesgoRepository riesgoRepository;
	private final HallazgoRepository hallazgoRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final InvitacionProyectoRepository invitacionProyectoRepository;

	public ProyectoSecurity(
			ProyectoMembresiaCache proyectoMembresiaCache,
			FaseRepository faseRepository,
			EvidenciaRepository evidenciaRepository,
			RiesgoRepository riesgoRepository,
			HallazgoRepository hallazgoRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			InvitacionProyectoRepository invitacionProyectoRepository) {
		this.proyectoMembresiaCache = proyectoMembresiaCache;
		this.faseRepository = faseRepository;
		this.evidenciaRepository = evidenciaRepository;
		this.riesgoRepository = riesgoRepository;
		this.hallazgoRepository = hallazgoRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.invitacionProyectoRepository = invitacionProyectoRepository;
	}

	public boolean esMiembro(Long proyectoId, Authentication authentication) {
		return esSuperadmin(authentication) || rolDe(proyectoId, authentication).isPresent();
	}

	public boolean esRevisor(Long proyectoId, Authentication authentication) {
		return esSuperadmin(authentication) || rolDe(proyectoId, authentication).map(RolProyecto::esRevisor).orElse(false);
	}

	public boolean esOperativo(Long proyectoId, Authentication authentication) {
		return esSuperadmin(authentication)
				|| rolDe(proyectoId, authentication).map(RolProyecto::esOperativo).orElse(false);
	}

	public boolean esMiembroDeFase(Long faseId, Authentication authentication) {
		return proyectoIdDeFase(faseId).map(proyectoId -> esMiembro(proyectoId, authentication)).orElse(false);
	}

	public boolean esRevisorDeFase(Long faseId, Authentication authentication) {
		return proyectoIdDeFase(faseId).map(proyectoId -> esRevisor(proyectoId, authentication)).orElse(false);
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

	public boolean esMiembroDeRiesgo(Long riesgoId, Authentication authentication) {
		return riesgoRepository
				.findById(riesgoId)
				.map(Riesgo::getFaseId)
				.flatMap(this::proyectoIdDeFase)
				.map(proyectoId -> esMiembro(proyectoId, authentication))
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
		if (esSuperadmin(authentication)) {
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

	private boolean esSuperadmin(Authentication authentication) {
		return authentication.getPrincipal() instanceof CustomUserDetails userDetails
				&& userDetails.getUsuario().getRolSistema() == RolSistema.SUPERADMIN;
	}
}
