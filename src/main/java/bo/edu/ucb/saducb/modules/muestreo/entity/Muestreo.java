package bo.edu.ucb.saducb.modules.muestreo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * El muestreo de la sub-fase 4.2: la poblacion importada, el cuestionario de la NIA 530 y la corrida ejecutada.
 *
 * <p>Los tres bloques, en ese orden: lo que trajo el Excel, lo que decide el auditor, y lo que fija una ejecucion.
 * Lo que el sistema deriva del cuestionario -riesgo de aceptacion incorrecta, factor de confiabilidad, factor de
 * expansion- no esta aca a proposito: se calcula en {@code ModeloMuestreoMum} cada vez que hace falta.
 */
@Entity
@Table(name = "muestreo")
@Getter
@Setter
public class Muestreo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	// --- Poblacion importada ---------------------------------------------------------------------

	@Column(name = "poblacion_nombre", length = 150)
	private String poblacionNombre;

	@Column(name = "total_registros_poblacion")
	private Integer totalRegistrosPoblacion;

	@Column(name = "total_monto_poblacion", precision = 16, scale = 2)
	private BigDecimal totalMontoPoblacion;

	// --- Cuestionario del auditor ----------------------------------------------------------------

	/** Error tolerable de la NIA 530: la materialidad de ejecucion que se fijo en 4.1. */
	@Column(name = "materialidad_ejecucion", precision = 14, scale = 2)
	private BigDecimal materialidadEjecucion;

	/** Incorreccion monetaria que el auditor espera encontrar. Nula o cero significa "no espero errores". */
	@Column(name = "incorreccion_esperada", precision = 14, scale = 2)
	private BigDecimal incorreccionEsperada;

	/** Normalmente copiado de la matriz de riesgos de 4.3. Con el siguiente campo determina el factor. */
	@Enumerated(EnumType.STRING)
	@Column(name = "riesgo_incorreccion_material", length = 20)
	private RiesgoIncorreccionMaterial riesgoIncorreccionMaterial;

	/** Si hay revision analitica u otra prueba sustantiva sobre la misma afirmacion. */
	@Column(name = "otros_procedimientos_sustantivos", nullable = false)
	private boolean otrosProcedimientosSustantivos;

	/** El juicio profesional detras del cuestionario, para el papel de trabajo (NIA 230). */
	@Column(name = "finalidad_prueba")
	private String finalidadPrueba;

	@Column(name = "cuenta_examinada")
	private String cuentaExaminada;

	@Column(name = "objetivo_prueba")
	private String objetivoPrueba;

	@Column(name = "poblacion_probada")
	private String poblacionProbada;

	@Column(name = "unidad_muestreo")
	private String unidadMuestreo;

	@Column(name = "procedimiento")
	private String procedimiento;

	@Column(name = "definicion_error")
	private String definicionError;

	@Column(name = "justificacion")
	private String justificacion;

	// --- Corrida ejecutada -----------------------------------------------------------------------

	/**
	 * Unidad monetaria donde arranco la seleccion sistematica, en [0, intervalo).
	 *
	 * <p>Es lo unico de una corrida que no se puede recalcular -el intervalo y el tamano salen del cuestionario, ver
	 * ModeloMuestreoMum- y por eso lo unico que se guarda. No nulo significa "esta muestra se ejecuto".
	 */
	@Column(name = "arranque_aleatorio", precision = 16, scale = 2)
	private BigDecimal arranqueAleatorio;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	@PrePersist
	void alCrear() {
		if (actualizadoEn == null) {
			actualizadoEn = OffsetDateTime.now();
		}
	}
}
