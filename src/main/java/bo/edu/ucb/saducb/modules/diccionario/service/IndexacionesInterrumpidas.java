package bo.edu.ucb.saducb.modules.diccionario.service;

import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * La incorporación de un documento a la IA corre dentro de la petición (ver {@link DiccionarioIaService}). Si el
 * backend se detiene a mitad de camino, el documento quedaba «Indexando…» para siempre (2026-10-08). Al arrancar no
 * puede haber ninguna en curso: las que figuran así pasan a ERROR, y el administrador las vuelve a incorporar.
 *
 * <p>Con varias instancias del backend, una que arranca marcaría la incorporación en curso de otra; el reintento la
 * corrige. Para la demostración (una instancia) no pasa.
 */
@Component
public class IndexacionesInterrumpidas {

	private static final Logger log = LoggerFactory.getLogger(IndexacionesInterrumpidas.class);

	private final DiccionarioDocumentoRepository repository;

	public IndexacionesInterrumpidas(DiccionarioDocumentoRepository repository) {
		this.repository = repository;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void marcar() {
		int marcadas = repository.marcarIndexacionesInterrumpidas();
		if (marcadas > 0) {
			log.warn("{} documento(s) quedaron «Indexando…» de una ejecución anterior: pasan a ERROR.", marcadas);
		}
	}
}
