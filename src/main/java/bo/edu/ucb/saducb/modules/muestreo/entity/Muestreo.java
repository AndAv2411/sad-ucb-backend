package bo.edu.ucb.saducb.modules.muestreo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un muestreo de la sub-fase 4.2: una población importada, la ficha de la prueba, los parámetros del sorteo y el
 * sorteo vigente. Una sub-fase puede tener varios, uno por población (V39).
 *
 * <p>Es <b>muestreo aleatorio simple de registros</b>, como el "Random Record Sampling" de CaseWare IDEA (acordado con
 * el equipo de auditoría, 2026-09-30): el tamaño lo decide el auditor —no hay cálculo detrás— y la {@link #semilla}
 * hace el sorteo reproducible. Ver {@code SorteoAleatorio}.
 */
@Entity
@Table(name = "muestreo")
@Getter
@Setter
public class Muestreo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false)
	private Long faseId;

	/** Cómo lo llama el equipo: "Cuentas por cobrar", "Inventarios"… */
	@Column(name = "nombre", nullable = false, length = 150)
	private String nombre;

	// --- Población importada ---------------------------------------------------------------------

	@Column(name = "poblacion_nombre", length = 150)
	private String poblacionNombre;

	@Column(name = "total_registros_poblacion")
	private Integer totalRegistrosPoblacion;

	/** Suma de los saldos que vinieron; los registros sin saldo no suman. */
	@Column(name = "total_monto_poblacion", precision = 16, scale = 2)
	private BigDecimal totalMontoPoblacion;

	/** Los nombres de las columnas del Excel de la población (V42), en orden; {@code null} si se importó antes. */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "columnas_poblacion")
	private List<String> columnasPoblacion;

	/**
	 * Cuáles de {@link #columnasPoblacion} son numéricas (V45): al menos un número y ningún texto. Decide qué filtros
	 * ofrece cada columna. {@code null} en las poblaciones anteriores a V42.
	 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "columnas_numericas_poblacion")
	private List<Boolean> columnasNumericasPoblacion;

	/**
	 * Qué columna del Excel cumple cada papel para el sistema (V42): {@code numero}, {@code codigo}, {@code descripcion}
	 * e {@code importe}, con su índice en {@link #columnasPoblacion} o {@code null} si no se eligió.
	 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "mapeo_poblacion")
	private Map<String, Integer> mapeoPoblacion;

	// --- Ficha de la prueba (V31): describe qué prueba es, no entra en ningún cálculo -------------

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

	/** El juicio profesional detrás del tamaño y de las partidas específicas, para el papel de trabajo (NIA 230). */
	@Column(name = "justificacion")
	private String justificacion;

	// --- Parámetros del sorteo, los mismos que pide IDEA -------------------------------------------

	/** Cuántos registros sortear. Lo decide el auditor. */
	@Column(name = "tamano_muestra")
	private Integer tamanoMuestra;

	/** La semilla del generador: con la misma, sobre los mismos datos, sale la misma muestra. */
	@Column(name = "semilla")
	private Long semilla;

	/** Primer y último número de registro (posición, 1..N) que entran al sorteo. Null: desde el primero / hasta el último. */
	@Column(name = "registro_desde")
	private Integer registroDesde;

	@Column(name = "registro_hasta")
	private Integer registroHasta;

	/** Si un mismo registro puede salir más de una vez. Desmarcado por defecto, como en IDEA. */
	@Column(name = "permitir_duplicados", nullable = false)
	private boolean permitirDuplicados = false;

	/** No nulo: hay un sorteo vigente. Cambiar la población, las partidas o un parámetro lo vuelve a null. */
	@Column(name = "ejecutado_en")
	private OffsetDateTime ejecutadoEn;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	@PrePersist
	void alCrear() {
		OffsetDateTime ahora = OffsetDateTime.now();
		if (creadoEn == null) {
			creadoEn = ahora;
		}
		if (actualizadoEn == null) {
			actualizadoEn = ahora;
		}
	}
}
