package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import java.util.List;
import java.util.Map;

/**
 * Cómo se llaman, en el Excel de la población, las columnas que usa el sistema (V42): para decir «Valor total» o
 * «Sueldo» donde hasta acá decía «Saldo», y «Artículo» o «Empleado» donde decía «Cliente». {@code null} la que no se
 * eligió. Para las poblaciones importadas antes de V42 no hay nombres: quien recibe {@code null} usa los de siempre.
 */
public record EtiquetasPoblacion(
		String numero,
		String codigo,
		String descripcion,
		String importe,
		/** Qué columna de {@code columnas} es el importe, para darle formato de monto; {@code null} si no hay. */
		Integer indiceImporte) {

	/** {@code null} si la población es anterior a V42 (no guardó sus columnas). */
	public static EtiquetasPoblacion de(Muestreo m) {
		List<String> columnas = m.getColumnasPoblacion();
		Map<String, Integer> mapeo = m.getMapeoPoblacion();
		if (columnas == null || mapeo == null) {
			return null;
		}
		return new EtiquetasPoblacion(
				nombre(columnas, mapeo.get("numero")),
				nombre(columnas, mapeo.get("codigo")),
				nombre(columnas, mapeo.get("descripcion")),
				nombre(columnas, mapeo.get("importe")),
				mapeo.get("importe"));
	}

	/** Si la población tiene una columna de importe. Las anteriores a V42 se toman como que sí (era el saldo). */
	public static boolean tieneImporte(Muestreo m) {
		return m.getMapeoPoblacion() == null || m.getMapeoPoblacion().get("importe") != null;
	}

	private static String nombre(List<String> columnas, Integer indice) {
		return indice == null || indice < 0 || indice >= columnas.size() ? null : columnas.get(indice);
	}
}
