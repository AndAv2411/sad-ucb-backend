package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.audit.AuditoriaService;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.PreguntaBancoNoEncontradaException;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.cuestionario.dto.BancoPreguntaLoteRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.BancoPreguntaRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.BancoPreguntaResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.LoteBancoResponse;
import bo.edu.ucb.saducb.modules.cuestionario.entity.BancoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.repository.BancoPreguntaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El banco de preguntas de control interno (V57, pedido de auditoría del 2026-10-08). Lo lee cualquier usuario (los
 * miembros lo usan en la 3.1); lo escribe solo el administrador, como el diccionario.
 *
 * <p>Cada pregunta tiene una <b>categoría</b> (V58), texto libre que pone el administrador: los ciclos son de cada
 * proyecto, así que el banco no habla de ciclos; al agregar una pregunta a la 3.1, el usuario elige el ciclo (o
 * ninguno).
 *
 * <p>Una pregunta repetida en su categoría no entra: se compara sin mayúsculas, tildes, espacios de más ni la
 * puntuación de los bordes ({@link #comparable}). Lo mismo vale al agregar del banco a la 3.1
 * ({@code PreguntaCuestionarioService}).
 */
@Service
public class BancoPreguntaService {

	private final BancoPreguntaRepository repository;
	private final AuditoriaService auditoriaService;

	@PersistenceContext
	private EntityManager entityManager;

	public BancoPreguntaService(BancoPreguntaRepository repository, AuditoriaService auditoriaService) {
		this.repository = repository;
		this.auditoriaService = auditoriaService;
	}

	@Transactional(readOnly = true)
	public List<BancoPreguntaResponse> listar() {
		return repository.findAllByOrderByCategoriaAscIdAsc().stream().map(BancoPreguntaResponse::desde).toList();
	}

	@Transactional
	public BancoPreguntaResponse crear(BancoPreguntaRequest request, Long usuarioId) {
		String categoria = NombreComparable.limpio(request.categoria());
		String texto = request.texto().strip();
		if (yaEsta(categoria, texto, null)) {
			throw new CampoInvalidoException("texto", "esa pregunta ya está en el banco, en «" + categoria + "»");
		}
		BancoPregunta p = new BancoPregunta();
		p.setCategoria(categoriaExistente(categoria));
		p.setTexto(texto);
		p.setCreadoPor(usuarioId);
		BancoPreguntaResponse creada = guardar(p);
		registrar("BANCO_PREGUNTA_CREADA", p);
		return creada;
	}

	/**
	 * Las repetidas (con el banco o dentro del mismo lote) se saltan y se cuentan. Una categoría nueva toma la forma con
	 * la que aparece primero; una que ya existe, la del banco.
	 */
	@Transactional
	public LoteBancoResponse crearLote(BancoPreguntaLoteRequest request, Long usuarioId) {
		List<BancoPregunta> banco = repository.findAllByOrderByCategoriaAscIdAsc();
		Map<String, String> categoriaPorClave = new HashMap<>();
		Set<String> vistas = new HashSet<>();
		for (BancoPregunta p : banco) {
			categoriaPorClave.putIfAbsent(NombreComparable.de(p.getCategoria()), p.getCategoria());
			vistas.add(clave(p.getCategoria(), p.getTexto()));
		}
		List<BancoPreguntaResponse> creadas = new ArrayList<>();
		int omitidas = 0;
		for (BancoPreguntaLoteRequest.Item item : request.preguntas()) {
			String categoria = categoriaPorClave.computeIfAbsent(
					NombreComparable.de(item.categoria()), k -> NombreComparable.limpio(item.categoria()));
			String texto = item.texto().strip();
			if (!vistas.add(clave(categoria, texto))) {
				omitidas++;
				continue;
			}
			BancoPregunta p = new BancoPregunta();
			p.setCategoria(categoria);
			p.setTexto(texto);
			p.setCreadoPor(usuarioId);
			creadas.add(guardar(p));
		}
		Map<String, Object> detalle = new LinkedHashMap<>();
		detalle.put("creadas", creadas.size());
		detalle.put("omitidas", omitidas);
		detalle.put("categorias", ActividadProyectoService.extracto(String.join(", ",
				creadas.stream().map(BancoPreguntaResponse::categoria).distinct().toList())));
		auditoriaService.registrar("BANCO_PREGUNTAS_CARGADAS", detalle);
		return new LoteBancoResponse(creadas, omitidas);
	}

	private static String clave(String categoria, String texto) {
		return NombreComparable.de(categoria) + "\n" + comparable(texto);
	}

	@Transactional
	public BancoPreguntaResponse actualizar(Long id, BancoPreguntaRequest request) {
		BancoPregunta p = obtener(id);
		if (request.version() != null && !Objects.equals(request.version(), p.getActualizadoEn())) {
			throw new OptimisticLockingFailureException("La versión enviada para la pregunta " + id + " del banco no coincide.");
		}
		String categoria = NombreComparable.limpio(request.categoria());
		String texto = request.texto().strip();
		if (yaEsta(categoria, texto, id)) {
			throw new CampoInvalidoException("texto", "esa pregunta ya está en el banco, en «" + categoria + "»");
		}
		p.setCategoria(categoriaExistente(categoria));
		p.setTexto(texto);
		BancoPreguntaResponse editada = guardar(p);
		registrar("BANCO_PREGUNTA_EDITADA", p);
		return editada;
	}

	/** Las preguntas que ya se copiaron a proyectos se quedan: son copias (banco_pregunta_id pasa a NULL). */
	@Transactional
	public void eliminar(Long id) {
		BancoPregunta p = obtener(id);
		registrar("BANCO_PREGUNTA_BORRADA", p);
		repository.delete(p);
	}

	/** A la bitácora del sistema: el banco no es de ningún proyecto (decisión del autor, 2026-10-09). */
	private void registrar(String accion, BancoPregunta p) {
		Map<String, Object> detalle = new LinkedHashMap<>();
		detalle.put("preguntaId", p.getId());
		detalle.put("categoria", p.getCategoria());
		detalle.put("texto", ActividadProyectoService.extracto(p.getTexto()));
		auditoriaService.registrar(accion, detalle);
	}

	@Transactional(readOnly = true)
	public List<BancoPregunta> obtenerVarias(List<Long> ids) {
		List<Long> distintos = ids.stream().distinct().toList();
		List<BancoPregunta> encontradas = repository.findAllById(distintos);
		if (encontradas.size() != distintos.size()) {
			throw new CampoInvalidoException("preguntaIds", "alguna pregunta ya no está en el banco: vuelve a abrirlo");
		}
		// En el orden del banco, no en el de la petición: así quedan en la 3.1 en el orden del documento.
		return encontradas.stream()
				.sorted((a, b) -> a.getId().compareTo(b.getId()))
				.toList();
	}

	/** Para comparar preguntas: sin mayúsculas, tildes, espacios de más ni signos en los bordes («¿…?», «….»). */
	public static String comparable(String texto) {
		return NombreComparable.de(texto).replaceAll("^[\\p{Punct}¿¡\\s]+|[\\p{Punct}¿¡\\s]+$", "");
	}

	private boolean yaEsta(String categoria, String texto, Long salvoId) {
		String clave = NombreComparable.de(categoria);
		String buscado = comparable(texto);
		return repository.findAllByOrderByCategoriaAscIdAsc().stream()
				.anyMatch(p -> !p.getId().equals(salvoId)
						&& NombreComparable.de(p.getCategoria()).equals(clave)
						&& comparable(p.getTexto()).equals(buscado));
	}

	/**
	 * La categoría escrita como ya está en el banco, si existe con otra forma («ventas y cuentas por cobrar» → «Ventas y
	 * cuentas por cobrar»): una misma categoría no se parte en dos por una mayúscula.
	 */
	private String categoriaExistente(String categoria) {
		String clave = NombreComparable.de(categoria);
		return repository.findAllByOrderByCategoriaAscIdAsc().stream()
				.map(BancoPregunta::getCategoria)
				.filter(c -> NombreComparable.de(c).equals(clave))
				.findFirst()
				.orElse(categoria);
	}

	private BancoPreguntaResponse guardar(BancoPregunta p) {
		repository.saveAndFlush(p);
		// Releer por el redondeo de actualizado_en a microsegundos (la versión del próximo PUT).
		entityManager.refresh(p);
		return BancoPreguntaResponse.desde(p);
	}

	private BancoPregunta obtener(Long id) {
		return repository.findById(id).orElseThrow(() -> new PreguntaBancoNoEncontradaException(id));
	}
}
