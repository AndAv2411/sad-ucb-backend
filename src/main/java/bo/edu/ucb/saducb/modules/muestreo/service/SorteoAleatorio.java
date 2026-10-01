package bo.edu.ucb.saducb.modules.muestreo.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToIntFunction;

/**
 * Muestreo aleatorio simple de registros, reproducible por semilla (V39): el equivalente del "Random Record Sampling"
 * de CaseWare IDEA que usa el equipo de auditoría.
 *
 * <p><b>Reproducible.</b> Con los mismos registros elegibles, en el mismo orden, el mismo tamaño y la misma semilla, sale
 * exactamente la misma selección. Por eso el generador es {@link Random}: su algoritmo —un generador congruencial
 * lineal de 48 bits— está fijado por la especificación de Java, no por la implementación, así que la misma semilla
 * da la misma secuencia en cualquier máquina y en cualquier versión. No se usa {@code SecureRandom} ni
 * {@code ThreadLocalRandom}, que no se pueden sembrar.
 *
 * <p><b>Sin duplicados</b> (lo normal, y lo que IDEA trae marcado): Fisher-Yates parcial — se baraja solo lo necesario
 * para sacar {@code n} registros distintos, cada uno con la misma probabilidad. <b>Con duplicados</b>: {@code n}
 * extracciones independientes, con reposición.
 *
 * <p>La selección se devuelve ordenada por número de registro, como la base de datos de muestra de IDEA; con
 * duplicados, el registro repetido aparece tantas veces como salió.
 *
 * <p>No es el mismo generador que IDEA —el de IDEA no está publicado—, así que la misma semilla en IDEA y acá no da
 * los mismos registros. Lo que se garantiza es lo que auditoría pidió: que el mismo sorteo, repetido en este sistema,
 * dé siempre lo mismo.
 */
public final class SorteoAleatorio {

	/** La mayor semilla que se ofrece al generar una: cabe en un entero de 32 bits, fácil de anotar en un papel. */
	public static final long SEMILLA_MAXIMA = 2_147_483_647L;

	private SorteoAleatorio() {
	}

	/** Una semilla nueva al azar, para cuando el auditor no trae una. Entre 1 y {@link #SEMILLA_MAXIMA}. */
	public static long nuevaSemilla() {
		return ThreadLocalRandom.current().nextLong(1, SEMILLA_MAXIMA + 1);
	}

	/**
	 * @param elegibles los registros que pueden salir, <b>en el orden de la población</b>
	 * @param numeroDeRegistro el número de registro de cada uno, para devolver la selección ordenada
	 * @param tamano cuántos sacar
	 * @param semilla la del generador
	 * @param conDuplicados si un registro puede salir más de una vez
	 * @throws IllegalArgumentException sin duplicados, si se piden más registros de los que hay
	 */
	public static <T> List<T> seleccionar(
			List<T> elegibles, ToIntFunction<T> numeroDeRegistro, int tamano, long semilla, boolean conDuplicados) {
		if (tamano < 0) {
			throw new IllegalArgumentException("El tamaño no puede ser negativo");
		}
		int m = elegibles.size();
		if (!conDuplicados && tamano > m) {
			throw new IllegalArgumentException("Se piden " + tamano + " registros y hay " + m);
		}
		Random generador = new Random(semilla);
		List<T> seleccion = new ArrayList<>(tamano);
		if (m == 0 || tamano == 0) {
			return seleccion;
		}
		if (conDuplicados) {
			for (int i = 0; i < tamano; i++) {
				seleccion.add(elegibles.get(generador.nextInt(m)));
			}
		} else {
			// Fisher-Yates parcial sobre los índices: la posición i recibe uno al azar de los que quedan.
			int[] indices = new int[m];
			for (int i = 0; i < m; i++) {
				indices[i] = i;
			}
			for (int i = 0; i < tamano; i++) {
				int j = i + generador.nextInt(m - i);
				int tmp = indices[i];
				indices[i] = indices[j];
				indices[j] = tmp;
				seleccion.add(elegibles.get(indices[i]));
			}
		}
		seleccion.sort(Comparator.comparingInt(numeroDeRegistro));
		return seleccion;
	}
}
