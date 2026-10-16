package bo.edu.ucb.saducb.modules.sistema.service;

import bo.edu.ucb.saducb.modules.sistema.entity.RegistroSistema;
import bo.edu.ucb.saducb.modules.sistema.repository.RegistroSistemaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guarda un registro en su propia transacción: el error que se registra casi siempre viene de una operación cuya
 * transacción se deshizo, y el registro no tiene que irse con ella. Es un bean aparte para que la anotación pase por el
 * proxy de Spring.
 */
@Component
public class RegistroSistemaEscritor {

	private final RegistroSistemaRepository repository;

	public RegistroSistemaEscritor(RegistroSistemaRepository repository) {
		this.repository = repository;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void guardar(RegistroSistema registro) {
		repository.save(registro);
	}
}
