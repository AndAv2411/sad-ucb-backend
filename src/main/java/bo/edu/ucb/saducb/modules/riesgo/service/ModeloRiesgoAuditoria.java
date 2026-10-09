package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;

/**
 * El modelo de riesgo de auditoría de las NIA, aplicado a un riesgo de la matriz 4.3.
 *
 * <pre>
 * impacto x probabilidad -> riesgo inherente        (bandas 1-5 bajo, 6-12 moderado, 15-25 alto)
 * riesgo de control      -> lo valora el auditor
 * inherente x control    -> riesgo de incorrección material
 * incorrección material  -> riesgo de detección aceptable (inverso, solo sugerido)
 * </pre>
 *
 * <p><b>El riesgo inherente sale del mapa de calor.</b> La NIA 315 valora el riesgo inherente por la verosimilitud
 * de que ocurra y la magnitud de su efecto, que es justo lo que la matriz ya pedía: no se le pregunta dos veces lo
 * mismo al auditor, y así la pantalla tiene una sola escala de riesgo en vez de dos que puedan contradecirse.
 *
 * <p><b>Los cortes de las bandas (5 y 12) también viven en el frontend</b>
 * ({@code sad-ucb-frontend/src/lib/riesgo.ts}), donde nacieron como decisión de color. Desde el 2026-09-17 son regla
 * de dominio, porque el nivel entra en el documento del MPA. Si se mueven, hay que moverlos en los dos lados: los
 * mismos nueve pares están pinchados en un test de cada repositorio.
 *
 * <p>La matriz es <b>simétrica</b> (inherente y control pesan igual) y <b>prudente</b>: un control fuerte sobre un
 * riesgo inherente alto baja un escalón, no dos, porque el control nunca elimina el riesgo inherente (NIA 315) y un
 * riesgo significativo exige respuesta sustantiva aunque los controles operen (NIA 330). Es el mismo criterio de las
 * bandas del mapa de calor: ante la duda, hacia arriba.
 */
public final class ModeloRiesgoAuditoria {

	/** Cortes de las bandas, espejo de `LIMITE_BAJO` y `LIMITE_MODERADO` del frontend. */
	private static final short LIMITE_BAJO = 5;
	private static final short LIMITE_MODERADO = 12;

	private ModeloRiesgoAuditoria() {
	}

	/**
	 * Riesgo inherente derivado de la puntuación (impacto x probabilidad). {@code null} mientras el riesgo no esté
	 * puntuado: sin impacto o sin probabilidad no hay nivel que inventar.
	 */
	public static NivelRiesgo inherenteDe(Short puntuacion) {
		if (puntuacion == null) {
			return null;
		}
		if (puntuacion <= LIMITE_BAJO) {
			return NivelRiesgo.BAJO;
		}
		return puntuacion <= LIMITE_MODERADO ? NivelRiesgo.MODERADO : NivelRiesgo.ALTO;
	}

	/**
	 * Riesgo de incorrección material = inherente x control. La tabla va escrita entera, con sus nueve casos, en vez
	 * de una fórmula: es el criterio profesional que alguien puede revisar y afinar, no una cuenta.
	 *
	 * <h2>Por qué no es la matriz del papel de la cátedra (decisión del 2026-09-24)</h2>
	 *
	 * <p>El caso MACOFI/SOBOCE trae su propia matriz, y <b>coincide con esta en solo 3 de los 9 casos</b>. La suya
	 * es <b>el menor de los dos</b>: con el control bajo, el riesgo de incorrección material es bajo, sin importar
	 * el inherente. Esta nunca baja de la mitad y en las seis casillas que difieren queda <b>más alta</b>:
	 *
	 * <pre>
	 * inherente x control   esta    la del papel
	 * Alto     x Moderado   ALTO    Moderado
	 * Alto     x Bajo       MODER.  Bajo
	 * Moderado x Alto       ALTO    Moderado
	 * Moderado x Bajo       MODER.  Bajo
	 * Bajo     x Alto       MODER.  Bajo
	 * Bajo     x Moderado   MODER.  Bajo
	 * </pre>
	 *
	 * <p><b>Se decidió quedarse con esta</b>, la lectura conservadora de la NIA 200, y cambiarla solo si la cátedra
	 * lo pide de forma explícita. El motivo: que el riesgo inherente sea alto y el de control bajo dé un riesgo de
	 * incorrección material <i>bajo</i> es discutible — la NIA 200 lo define como inherente x control, y con
	 * inherente alto rara vez se baja a bajo. Del lado conservador el error es pedir más evidencia de la necesaria;
	 * del otro, firmar una opinión con menos respaldo del que correspondía.
	 *
	 * <p><b>La consecuencia está medida</b> y hay que saberla: esto alimenta el factor de 4.2 y por lo tanto el
	 * tamaño de la muestra (alto 3,00; moderado 2,49; bajo 1,80). Con los datos del caso MACOFI su papel llega a
	 * riesgo bajo y saca 136 elementos; este modelo da moderado y 242. Si alguien compara los dos resultados, la
	 * diferencia sale de acá y no de un error de cálculo.
	 */
	public static NivelRiesgo incorreccionMaterial(NivelRiesgo inherente, NivelRiesgo control) {
		if (inherente == null || control == null) {
			return null;
		}
		return switch (inherente) {
			case ALTO -> switch (control) {
				case ALTO, MODERADO -> NivelRiesgo.ALTO;
				case BAJO -> NivelRiesgo.MODERADO;
			};
			case MODERADO -> switch (control) {
				case ALTO -> NivelRiesgo.ALTO;
				case MODERADO, BAJO -> NivelRiesgo.MODERADO;
			};
			case BAJO -> switch (control) {
				case ALTO, MODERADO -> NivelRiesgo.MODERADO;
				case BAJO -> NivelRiesgo.BAJO;
			};
		};
	}

	/**
	 * Riesgo de detección aceptable sugerido: el inverso del de incorrección material. Cuanto más alto es el riesgo
	 * de que la incorrección exista, menos riesgo se puede aceptar de no detectarla — o sea, más pruebas sustantivas.
	 *
	 * <p>Es una <b>sugerencia</b>: lo que se guarda es lo que el auditor decide.
	 */
	/**
	 * El nivel con el que la IA lee un riesgo: el de incorrección material si ya se valoró el control; si no, el
	 * inherente; null sin valorar. Lo usan las sugerencias de 5.3 y de 5.1.
	 */
	public static NivelRiesgo nivelVigente(Short puntuacion, NivelRiesgo control) {
		NivelRiesgo inherente = inherenteDe(puntuacion);
		NivelRiesgo material = incorreccionMaterial(inherente, control);
		return material != null ? material : inherente;
	}

	public static NivelRiesgo deteccionSugerida(NivelRiesgo incorreccionMaterial) {
		if (incorreccionMaterial == null) {
			return null;
		}
		return switch (incorreccionMaterial) {
			case ALTO -> NivelRiesgo.BAJO;
			case MODERADO -> NivelRiesgo.MODERADO;
			case BAJO -> NivelRiesgo.ALTO;
		};
	}
}
