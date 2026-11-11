package bo.edu.ucb.saducb.modules.riesgo.entity;

/**
 * Catálogo de factores de riesgo de fraude de la sub-fase 4.3 (V72), redactados a partir del Anexo 1 de la NIA 240 en
 * forma resumida para la práctica. Es la lista de la propuesta aprobada por el Dr. Mendoza el 2026-11-11, sin cambios.
 * El orden de declaración es el de la pantalla. Un factor nuevo se agrega al final de su grupo con un código nuevo:
 * los códigos se guardan en la base, así que no se renombran ni se reutilizan.
 */
public enum FactorFraude {

	I1(Grupo.INCENTIVOS, "La estabilidad financiera o la rentabilidad de la entidad está amenazada por la competencia, "
			+ "cambios del mercado, caída de la demanda o pérdidas operativas."),
	I2(Grupo.INCENTIVOS, "La entidad muestra un crecimiento o una rentabilidad poco habituales frente a otras empresas del "
			+ "sector."),
	I3(Grupo.INCENTIVOS, "La gerencia tiene presión de terceros (bancos, inversionistas, acreedores) por cumplir "
			+ "expectativas de resultados, obtener financiamiento o respetar condiciones de préstamos."),
	I4(Grupo.INCENTIVOS, "Una parte importante de la remuneración de la gerencia depende de alcanzar metas de resultados."),
	I5(Grupo.INCENTIVOS, "La gerencia o el personal tienen metas financieras exigentes impuestas por el directorio o los "
			+ "dueños."),
	I6(Grupo.INCENTIVOS, "Hay personas con acceso a efectivo u otros bienes que tienen problemas financieros personales o "
			+ "una relación conflictiva con la entidad."),

	O1(Grupo.OPORTUNIDADES, "Hay transacciones importantes con partes relacionadas fuera del curso normal del negocio."),
	O2(Grupo.OPORTUNIDADES, "Hay saldos que dependen de estimaciones subjetivas o difíciles de comprobar."),
	O3(Grupo.OPORTUNIDADES, "Hay transacciones inusuales o complejas, sobre todo cerca del cierre del ejercicio."),
	O4(Grupo.OPORTUNIDADES, "La dirección está dominada por una sola persona o un grupo pequeño, sin una supervisión "
			+ "efectiva."),
	O5(Grupo.OPORTUNIDADES, "La estructura de la organización es compleja o inestable, con rotación frecuente de "
			+ "directivos."),
	O6(Grupo.OPORTUNIDADES, "El control interno es deficiente: falta de segregación de funciones, controles de acceso "
			+ "débiles o rotación alta del personal de contabilidad."),
	O7(Grupo.OPORTUNIDADES, "La entidad maneja montos importantes de efectivo o bienes de valor fáciles de sustraer."),

	A1(Grupo.ACTITUDES, "La gerencia no comunica ni hace cumplir valores éticos, o lo hace de forma poco efectiva."),
	A2(Grupo.ACTITUDES, "La gerencia que no es del área financiera interviene demasiado en la elección de políticas "
			+ "contables o estimaciones."),
	A3(Grupo.ACTITUDES, "La entidad o su gerencia tienen antecedentes de incumplimiento de leyes o de reclamos por fraude."),
	A4(Grupo.ACTITUDES, "La gerencia no corrige a tiempo las deficiencias de control interno que conoce."),
	A5(Grupo.ACTITUDES, "La relación entre la gerencia y el auditor actual o anterior es tensa."),
	A6(Grupo.ACTITUDES, "Hay indiferencia ante los controles o tolerancia a pequeñas irregularidades.");

	/** Los tres grupos de la NIA 240, con el nombre que se muestra. */
	public enum Grupo {
		INCENTIVOS("Incentivos o presiones"),
		OPORTUNIDADES("Oportunidades"),
		ACTITUDES("Actitudes o racionalizaciones");

		private final String nombre;

		Grupo(String nombre) {
			this.nombre = nombre;
		}

		public String nombre() {
			return nombre;
		}
	}

	private final Grupo grupo;
	private final String texto;

	FactorFraude(Grupo grupo, String texto) {
		this.grupo = grupo;
		this.texto = texto;
	}

	public Grupo grupo() {
		return grupo;
	}

	public String texto() {
		return texto;
	}
}
