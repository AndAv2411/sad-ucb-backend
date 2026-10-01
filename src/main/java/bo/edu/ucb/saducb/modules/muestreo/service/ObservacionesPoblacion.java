package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Lo que conviene mirar de una población antes de sortear, encontrado con <b>aritmética</b>: saldos por encima de la
 * materialidad, registros sin saldo, negativos, en cero y códigos repetidos.
 *
 * <p>Sucede a la revisión del muestreo por unidad monetaria (2026-09-24): con el muestreo aleatorio simple (V39) ya no
 * hay intervalo, así que la regla del intervalo se fue, y como no todos los registros tienen saldo se sumó la de
 * "sin saldo". <b>Ninguna regla inventa un umbral</b>: la única con umbral usa la materialidad de ejecución de 4.1, y
 * si no está, simplemente no se aplica.
 *
 * <p><b>Señala, no marca.</b> Marcar una partida específica sigue siendo una decisión del auditor. Y a pedido de
 * auditoría (2026-09-30), el detalle no se muestra como una lista larga en la pantalla: la pantalla lleva los
 * recuentos, y el detalle registro por registro se descarga en un .txt ({@link #comoTexto}).
 */
public final class ObservacionesPoblacion {

	/** Una regla y los registros que la cumplen. */
	public record Grupo(String clave, String titulo, String sugerencia, List<PoblacionElemento> registros) {
	}

	private ObservacionesPoblacion() {
	}

	/** @param materialidadEjecucion la de 4.1; {@code null} si todavía no está, y entonces esa regla no se aplica */
	public static List<Grupo> revisar(List<PoblacionElemento> registros, BigDecimal materialidadEjecucion) {
		Map<String, Long> vecesPorCodigo = registros.stream()
				.map(PoblacionElemento::getCodigo)
				.filter(c -> c != null && !c.isBlank())
				.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

		List<Grupo> grupos = new ArrayList<>();
		if (materialidadEjecucion != null && materialidadEjecucion.signum() > 0) {
			grupos.add(grupo(registros, "SOBRE_MATERIALIDAD",
					"Saldo igual o mayor que la materialidad de ejecución",
					"Por sí solos pueden ser materiales: conviene examinarlos como partidas específicas.",
					e -> e.getSaldo() != null && e.getSaldo().compareTo(materialidadEjecucion) >= 0));
		}
		grupos.add(grupo(registros, "SIN_SALDO", "Registros sin saldo",
				"Entran al sorteo igual que el resto. Conviene confirmar que la falta de saldo es real y no un error de la planilla.",
				e -> e.getSaldo() == null));
		grupos.add(grupo(registros, "NEGATIVO", "Saldos negativos",
				"En una cuenta de saldo deudor suelen ser saldos acreedores o errores de registro: conviene revisarlos aparte.",
				e -> e.getSaldo() != null && e.getSaldo().signum() < 0));
		grupos.add(grupo(registros, "CERO", "Saldos en cero",
				"Pueden ser cuentas canceladas que siguen en la planilla.",
				e -> e.getSaldo() != null && e.getSaldo().signum() == 0));
		grupos.add(grupo(registros, "CODIGO_REPETIDO", "Códigos que se repiten",
				"Un mismo código en más de un registro puede ser un duplicado.",
				e -> e.getCodigo() != null && !e.getCodigo().isBlank() && vecesPorCodigo.getOrDefault(e.getCodigo(), 0L) > 1));
		return grupos;
	}

	/**
	 * Cuántos saldos positivos vienen sin centavos. Un recuento y no una regla por registro: probado con la planilla real
	 * de la cátedra, marcaba 93 de 462 filas y ahogaba al resto (ver la revisión anterior).
	 */
	public static int contarImportesSinCentavos(List<PoblacionElemento> registros) {
		return (int) registros.stream()
				.filter(e -> e.getSaldo() != null && e.getSaldo().signum() > 0)
				.filter(e -> e.getSaldo().stripTrailingZeros().scale() <= 0)
				.count();
	}

	/** El detalle para descargar: encabezado, una sección por regla con sus registros, y el recuento de redondos. */
	public static String comoTexto(
			String muestreo,
			String poblacion,
			List<PoblacionElemento> registros,
			BigDecimal totalMonto,
			BigDecimal materialidadEjecucion,
			String simboloMoneda,
			OffsetDateTime generado) {
		List<Grupo> grupos = revisar(registros, materialidadEjecucion);
		StringBuilder t = new StringBuilder();
		t.append("OBSERVACIONES SOBRE LA POBLACIÓN\n");
		t.append("================================\n\n");
		t.append("Muestreo:  ").append(muestreo).append('\n');
		t.append("Población: ").append(poblacion == null ? "(sin nombre)" : poblacion).append(" — ")
				.append(registros.size()).append(registros.size() == 1 ? " registro" : " registros")
				.append(", saldo total ").append(monto(totalMonto, simboloMoneda)).append('\n');
		t.append("Materialidad de ejecución (4.1): ")
				.append(materialidadEjecucion == null ? "todavía no se definió; la regla que la usa no se aplicó"
						: monto(materialidadEjecucion, simboloMoneda))
				.append('\n');
		t.append("Generado:  ").append(generado.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))).append("\n\n");
		t.append("Son observaciones aritméticas: señalan registros para mirar, no los marcan. Marcar una partida\n");
		t.append("específica es una decisión del auditor, y la partida específica no vuelve a entrar al sorteo.\n");
		t.append("\"Reg.\" es el número de registro (el orden de importación); \"N.º\" es el que traía el Excel.\n");

		int numero = 1;
		for (Grupo g : grupos) {
			t.append("\n\n").append(numero++).append(". ").append(g.titulo()).append(" (").append(g.registros().size())
					.append(")\n");
			t.append("   ").append(g.sugerencia()).append('\n');
			if (g.registros().isEmpty()) {
				t.append("   Ninguno.\n");
				continue;
			}
			t.append('\n');
			t.append(String.format("   %6s  %8s  %-14s  %-32s  %18s%n", "Reg.", "N.º", "Código", "Cliente", "Saldo"));
			for (PoblacionElemento e : g.registros()) {
				t.append(String.format("   %6d  %8s  %-14s  %-32s  %18s%s%n",
						e.getPosicion(),
						e.getNumeroFila() == null ? "" : e.getNumeroFila(),
						recortar(e.getCodigo(), 14),
						recortar(e.getCliente(), 32),
						e.getSaldo() == null ? "(sin saldo)" : monto(e.getSaldo(), simboloMoneda),
						e.isSeleccionado() ? "  [partida específica]" : ""));
			}
		}
		int conSaldo = (int) registros.stream().filter(e -> e.getSaldo() != null && e.getSaldo().signum() > 0).count();
		t.append("\n\nImportes sin centavos: ").append(contarImportesSinCentavos(registros)).append(" de ").append(conSaldo)
				.append(" saldos positivos. Muchos redondos pueden indicar estimaciones o asientos manuales.\n");
		return t.toString();
	}

	private static Grupo grupo(
			List<PoblacionElemento> registros, String clave, String titulo, String sugerencia, Predicate<PoblacionElemento> cumple) {
		return new Grupo(clave, titulo, sugerencia, registros.stream().filter(cumple).toList());
	}

	private static String recortar(String texto, int largo) {
		if (texto == null) {
			return "";
		}
		return texto.length() <= largo ? texto : texto.substring(0, largo - 1) + "…";
	}

	/** "Bs 1.234,56": el formato boliviano, el mismo de la pantalla y del borrador del MPA. */
	static String monto(BigDecimal valor, String simbolo) {
		if (valor == null) {
			return "—";
		}
		DecimalFormatSymbols simbolos = new DecimalFormatSymbols();
		simbolos.setGroupingSeparator('.');
		simbolos.setDecimalSeparator(',');
		simbolos.setMinusSign('-');
		DecimalFormat formato = new DecimalFormat("#,##0.00", simbolos);
		return (simbolo == null || simbolo.isBlank() ? "" : simbolo + " ") + formato.format(valor);
	}
}
