package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import bo.edu.ucb.saducb.modules.alcance.repository.AlcanceObjetivoRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.EquipoEncargoRepository;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExternoCompetidor;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoCompetidorRepository;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoRepository;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.shared.ia.Enmascarador;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * El enmascarador de un proyecto, con todo lo que el sistema sabe que es un nombre: la razón social de la entidad y de
 * sus competidores (1.1), el equipo del encargo (2.1) y los miembros del proyecto. Lo usan los dos puntos de la IA
 * —riesgos en 4.3 y procedimientos en 5.1—, así que enmascaran exactamente lo mismo.
 *
 * <p>Los cuestionarios suelen firmarlos personas del equipo o de la entidad, y "Juan Pérez, contador" es justo lo que no
 * tiene que llegarle al proveedor del modelo.
 */
@Component
public class EnmascaradoDelProyecto {

	private final EntornoExternoRepository entornoExternoRepository;
	private final EntornoExternoCompetidorRepository competidorRepository;
	private final AlcanceObjetivoRepository alcanceObjetivoRepository;
	private final EquipoEncargoRepository equipoEncargoRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final UsuarioRepository usuarioRepository;

	public EnmascaradoDelProyecto(
			EntornoExternoRepository entornoExternoRepository,
			EntornoExternoCompetidorRepository competidorRepository,
			AlcanceObjetivoRepository alcanceObjetivoRepository,
			EquipoEncargoRepository equipoEncargoRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			UsuarioRepository usuarioRepository) {
		this.entornoExternoRepository = entornoExternoRepository;
		this.competidorRepository = competidorRepository;
		this.alcanceObjetivoRepository = alcanceObjetivoRepository;
		this.equipoEncargoRepository = equipoEncargoRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.usuarioRepository = usuarioRepository;
	}

	/** Un enmascarador nuevo —dura lo que dura la petición— con los nombres del proyecto ya registrados. */
	public Enmascarador para(Proyecto proyecto, Map<String, Long> faseIdPorCodigo) {
		Enmascarador e = new Enmascarador();
		e.registrarRazonSocial(proyecto.getRazonSocial(), "ENTIDAD");
		Long fase11 = faseIdPorCodigo.get("1.1");
		if (fase11 != null) {
			entornoExternoRepository.findByFaseId(fase11).ifPresent(entorno ->
					competidorRepository.findByEntornoExternoIdOrderByOrden(entorno.getId()).stream()
							.map(EntornoExternoCompetidor::getRazonSocial)
							.forEach(r -> e.registrarRazonSocial(r, "COMPETIDOR")));
		}
		Long fase21 = faseIdPorCodigo.get("2.1");
		AlcanceObjetivo alcance = fase21 == null ? null : alcanceObjetivoRepository.findByFaseId(fase21).orElse(null);
		if (alcance != null) {
			equipoEncargoRepository.findByAlcanceObjetivoIdOrderByOrden(alcance.getId()).stream()
					.map(EquipoEncargo::getNombre)
					.forEach(n -> e.registrar(n, "PERSONA"));
		}
		List<Long> usuarios = proyectoMiembroRepository.findByProyectoId(proyecto.getId()).stream()
				.map(ProyectoMiembro::getUsuarioId)
				.toList();
		usuarioRepository.findAllById(usuarios).stream().map(Usuario::getNombre).forEach(n -> e.registrar(n, "PERSONA"));
		return e;
	}
}
