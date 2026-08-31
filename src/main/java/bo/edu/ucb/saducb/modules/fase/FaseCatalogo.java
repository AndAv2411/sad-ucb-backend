package bo.edu.ucb.saducb.modules.fase;

import java.util.List;
import java.util.Map;

/** Catálogo fijo de las 5 fases padre y sus 11 sub-fases, definido en HANDOFF.md §4. */
public final class FaseCatalogo {

	public record Definicion(String codigo, String nombre, short fasePadre, short orden) {
	}

	public static final List<Definicion> SUB_FASES = List.of(
			new Definicion("1.1", "Entorno externo", (short) 1, (short) 1),
			new Definicion("1.2", "Naturaleza de la entidad", (short) 1, (short) 2),
			new Definicion("2.1", "Alcance y objetivos", (short) 2, (short) 3),
			new Definicion("2.2", "Tiempo y recursos", (short) 2, (short) 4),
			new Definicion("3.1", "Cuestionarios de control interno", (short) 3, (short) 5),
			new Definicion("3.2", "Flujogramas", (short) 3, (short) 6),
			new Definicion("4.1", "Cálculo de materialidad", (short) 4, (short) 7),
			new Definicion("4.2", "Muestreo de auditoría", (short) 4, (short) 8),
			new Definicion("4.3", "Evaluación de riesgos", (short) 4, (short) 9),
			new Definicion("5.1", "Programas de auditoría", (short) 5, (short) 10),
			new Definicion("5.2", "Elaboración del MPA", (short) 5, (short) 11));

	public static final Map<Short, String> NOMBRES_FASE_PADRE = Map.of(
			(short) 1, "Conocimiento y comprensión de la entidad",
			(short) 2, "Alcance y objetivos",
			(short) 3, "Análisis de control interno",
			(short) 4, "Análisis de riesgos y materialidad",
			(short) 5, "Elaboración del MPA");

	private FaseCatalogo() {
	}
}
