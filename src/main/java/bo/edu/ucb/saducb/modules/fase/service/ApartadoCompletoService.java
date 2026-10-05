package bo.edu.ucb.saducb.modules.fase.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.fase.ApartadosDeFicha;
import bo.edu.ucb.saducb.modules.fase.dto.ApartadoCompletoResponse;
import bo.edu.ucb.saducb.modules.fase.entity.ApartadoCompleto;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.ApartadoCompletoRepository;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Las marcas de «Completo» de los apartados de las fichas de texto (V46, 2026-10-04, pedido del autor): un apartado se
 * da por completo cuando lo marca una persona. Ver {@link ApartadosDeFicha} para cuáles existen.
 *
 * <p>Marcar es escribir contenido de la sub-fase: se puede mientras se pueda editar (no revisada ni aprobada) y, si
 * estaba «Por iniciar», la pasa a «En proceso», igual que guardar el formulario ({@link FaseService#registrarEdicion}).
 * Desmarcar solo valida que se pueda editar: retirar una marca no empieza el trabajo de nadie.
 */
@Service
public class ApartadoCompletoService {

	private final ApartadoCompletoRepository apartadoCompletoRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final UsuarioRepository usuarioRepository;

	public ApartadoCompletoService(
			ApartadoCompletoRepository apartadoCompletoRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			UsuarioRepository usuarioRepository) {
		this.apartadoCompletoRepository = apartadoCompletoRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.usuarioRepository = usuarioRepository;
	}

	@Transactional(readOnly = true)
	public List<ApartadoCompletoResponse> listar(Long faseId) {
		obtenerFase(faseId);
		List<ApartadoCompleto> marcas = apartadoCompletoRepository.findByFaseIdOrderByMarcadoEn(faseId);
		Map<Long, String> nombres = usuarioRepository
				.findAllById(marcas.stream().map(ApartadoCompleto::getMarcadoPor).distinct().toList())
				.stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
		return marcas.stream()
				.map(m -> ApartadoCompletoResponse.desde(m, nombres.get(m.getMarcadoPor())))
				.toList();
	}

	@Transactional
	public ApartadoCompletoResponse marcar(Long faseId, String clave, String huella) {
		validarClave(obtenerFase(faseId), clave);
		faseService.registrarEdicion(faseId);
		Usuario usuario = usuarioAutenticado();
		apartadoCompletoRepository.marcar(faseId, clave, huella, usuario.getId());
		ApartadoCompleto marca = apartadoCompletoRepository.findByFaseIdAndClave(faseId, clave).orElseThrow();
		return ApartadoCompletoResponse.desde(marca, usuario.getNombre());
	}

	@Transactional
	public void desmarcar(Long faseId, String clave) {
		validarClave(obtenerFase(faseId), clave);
		faseService.validarNoAprobada(faseId);
		apartadoCompletoRepository.desmarcar(faseId, clave);
	}

	private static void validarClave(Fase fase, String clave) {
		if (!ApartadosDeFicha.existe(fase.getCodigo(), clave)) {
			throw new CampoInvalidoException("clave", "la sub-fase " + fase.getCodigo() + " no tiene el apartado «" + clave + "»");
		}
	}

	private Fase obtenerFase(Long faseId) {
		return faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
	}

	/** Quien marca. Las peticiones de escritura siempre llegan autenticadas; sin sesión no se llega hasta acá. */
	private static Usuario usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario();
		}
		throw new AccessDeniedException("Sin sesión");
	}
}
