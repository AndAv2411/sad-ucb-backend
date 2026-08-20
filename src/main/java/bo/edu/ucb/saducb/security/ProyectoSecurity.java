package bo.edu.ucb.saducb.security;

import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("proyectoSecurity")
public class ProyectoSecurity {

	private final ProyectoMembresiaCache proyectoMembresiaCache;

	public ProyectoSecurity(ProyectoMembresiaCache proyectoMembresiaCache) {
		this.proyectoMembresiaCache = proyectoMembresiaCache;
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
