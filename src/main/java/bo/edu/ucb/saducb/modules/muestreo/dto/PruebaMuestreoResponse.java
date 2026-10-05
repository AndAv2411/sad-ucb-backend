package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * El sorteo de prueba guardado de un muestreo (B6, V47), comparado con la muestra. {@code ejecutadoEn} en {@code null}
 * y {@code elementos} vacío si todavía no se probó (o si un cambio de parámetros lo dejó sin efecto, como a la
 * muestra).
 *
 * @param elementos solo los sorteados por la prueba: las partidas específicas son las mismas que en la muestra
 * @param coincidenConLaMuestra cuántos de los sorteados por la prueba están también entre los de la muestra (contando
 *     repeticiones); {@code null} si no hay muestra con que comparar
 * @param mismaSemilla si la prueba se hizo con la semilla principal: con los mismos parámetros, tiene que coincidir
 *     entera, y es la forma de comprobar que el sorteo se reproduce
 */
public record PruebaMuestreoResponse(
		OffsetDateTime ejecutadoEn,
		Long semilla,
		Long semillaPrincipal,
		boolean mismaSemilla,
		Integer tamanoMuestra,
		int partidasEspecificas,
		List<MuestreoElementoResponse> elementos,
		Integer coincidenConLaMuestra,
		int sorteadosEnLaMuestra,
		List<String> columnas,
		EtiquetasPoblacion etiquetas) {
}
