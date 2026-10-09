package bo.edu.ucb.saducb.modules.diccionario.service;

import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import bo.edu.ucb.saducb.shared.ia.UsoIa;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Qué documentos de la base no consulta una sugerencia de la IA (V60): los que el administrador limitó a otros usos.
 * Se manda la lista de excluidos, no la de permitidos: un documento sin límite —casi todos— no viaja, y sirve para
 * cualquier uso, también uno nuevo.
 */
@Component
public class DocumentosPorUsoIa {

	private final DiccionarioDocumentoRepository repository;

	public DocumentosPorUsoIa(DiccionarioDocumentoRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public List<Long> excluidosPara(UsoIa uso) {
		return repository.findAll().stream()
				.filter(d -> d.getUsosIa() != null && !d.getUsosIa().isEmpty() && !d.getUsosIa().contains(uso.name()))
				.map(DiccionarioDocumento::getId)
				.sorted()
				.toList();
	}
}
