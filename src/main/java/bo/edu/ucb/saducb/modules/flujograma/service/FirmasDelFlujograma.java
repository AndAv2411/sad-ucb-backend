package bo.edu.ucb.saducb.modules.flujograma.service;

import bo.edu.ucb.saducb.common.exception.FirmaBloqueadaException;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.service.CondicionDeFirma;
import bo.edu.ucb.saducb.modules.flujograma.entity.EstadoFlujograma;
import bo.edu.ucb.saducb.modules.flujograma.service.FlujogramasDeLaFase.CicloConFlujograma;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Las firmas de la 3.2 según el flujograma de cada ciclo (V63, P8 de la presentación del 2026-10-13), igual que las
 * preguntas de la 3.1:
 *
 * <ul>
 *   <li><b>Preparado</b>: sin flujogramas rechazados, que hay que corregir antes de entregar. Los pendientes sí: son lo
 *       que el revisor revisa después.
 *   <li><b>Revisado</b> y <b>Aprobado</b>: sin pendientes ni rechazados.
 * </ul>
 *
 * Una 3.2 sin flujogramas en ningún ciclo se firma como antes. Rechazar con la sub-fase ya preparada no la observa sola
 * (decisión del autor del 2026-10-15): sigue preparada, con «Revisado» bloqueado, hasta que se corrija o el revisor la
 * observe.
 */
@Component
public class FirmasDelFlujograma implements CondicionDeFirma {

	private final FlujogramasDeLaFase flujogramas;

	public FirmasDelFlujograma(FlujogramasDeLaFase flujogramas) {
		this.flujogramas = flujogramas;
	}

	@Override
	public void verificar(Fase fase, Firma firma) {
		if (!FlujogramasDeLaFase.CODIGO_FASE.equals(fase.getCodigo())) {
			return;
		}
		List<CicloConFlujograma> ciclos = flujogramas.de(fase);
		List<String> faltas = new ArrayList<>();
		if (firma != Firma.PREPARAR) {
			describir(ciclos, EstadoFlujograma.PENDIENTE, "pendiente de revisión", "pendientes de revisión")
					.ifPresent(faltas::add);
		}
		describir(ciclos, EstadoFlujograma.RECHAZADO, "rechazado", "rechazados").ifPresent(faltas::add);
		if (faltas.isEmpty()) {
			return;
		}
		String queda = faltas.size() == 1 && faltas.get(0).startsWith("1 ") ? "queda " : "quedan ";
		String mensaje = "No se puede " + firma.accion() + " la sub-fase: " + queda + String.join(" y ", faltas) + ".";
		if (firma == Firma.PREPARAR) {
			long rechazados = ciclos.stream().filter(c -> c.estado() == EstadoFlujograma.RECHAZADO).count();
			mensaje += (rechazados == 1 ? " Corrígelo" : " Corrígelos") + " antes de entregarla a revisión.";
		}
		throw new FirmaBloqueadaException(mensaje);
	}

	/** «2 flujogramas pendientes de revisión (Compras, Ventas)», o nada si no hay en ese estado. */
	private static Optional<String> describir(
			List<CicloConFlujograma> ciclos, EstadoFlujograma estado, String singular, String plural) {
		List<String> nombres = ciclos.stream()
				.filter(c -> c.estado() == estado)
				.map(CicloConFlujograma::cicloNombre)
				.toList();
		if (nombres.isEmpty()) {
			return Optional.empty();
		}
		int n = nombres.size();
		return Optional.of(n + (n == 1 ? " flujograma " + singular : " flujogramas " + plural) + " ("
				+ nombres.stream().collect(Collectors.joining(", ")) + ")");
	}
}
