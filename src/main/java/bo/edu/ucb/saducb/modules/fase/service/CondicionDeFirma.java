package bo.edu.ucb.saducb.modules.fase.service;

import bo.edu.ucb.saducb.modules.fase.entity.Fase;

/**
 * Lo que una sub-fase exige de su contenido antes de una firma (V48). {@link FaseService} llama a todas las que haya,
 * después de comprobar que el estado de la sub-fase admite la firma; la que no se cumpla lanza
 * {@code FirmaBloqueadaException} diciendo qué falta.
 *
 * <p>Es una interfaz para que el módulo de cada contenido ponga su regla sin que {@code FaseService} dependa de él: el
 * servicio del contenido ya depende de {@code FaseService} para guardar, y al revés sería un ciclo. Hoy son la del
 * cuestionario de la 3.1 y la de los flujogramas de la 3.2 (V63). Observar, retirar y deshacer la revisión no pasan por acá: son la salida, no se bloquean.
 */
public interface CondicionDeFirma {

	enum Firma {
		PREPARAR("marcar como preparada"),
		REVISAR("marcar como revisada"),
		APROBAR("aprobar");

		private final String accion;

		Firma(String accion) {
			this.accion = accion;
		}

		/** «No se puede marcar como revisada la sub-fase…». */
		public String accion() {
			return accion;
		}
	}

	void verificar(Fase fase, Firma firma);
}
