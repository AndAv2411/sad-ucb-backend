package bo.edu.ucb.saducb.shared.ia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Registro de cada consulta a la IA, para la auditoría académica (HANDOFF.md §7): el docente puede ver qué se le
 * preguntó al modelo y qué respondió. Se guarda <b>enmascarado</b>, tal como salió del backend: el registro no es
 * una puerta trasera a los nombres reales que el enmascarado protegió.
 */
@Entity
@Table(name = "rag_consulta_log")
@Getter
@NoArgsConstructor
public class RagConsultaLog {

	/** Los valores que admite el CHECK de la columna tipo_consulta (V1). */
	public static final String SUGERENCIA_RIESGO = "SUGERENCIA_RIESGO";
	/** Desde V33. */
	public static final String SUGERENCIA_PROCEDIMIENTO = "SUGERENCIA_PROCEDIMIENTO";
	/** Desde V56 (B7c). */
	public static final String SUGERENCIA_ASUNTO_CLAVE = "SUGERENCIA_ASUNTO_CLAVE";
	/** Preguntas del cuestionario de control interno de la 3.1 (V74). */
	public static final String SUGERENCIA_PREGUNTA_CONTROL = "SUGERENCIA_PREGUNTA_CONTROL";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id")
	private Long usuarioId;

	@Column(name = "proyecto_id")
	private Long proyectoId;

	@Column(name = "tipo_consulta", length = 30)
	private String tipoConsulta;

	@Column(name = "prompt")
	private String prompt;

	@Column(name = "respuesta")
	private String respuesta;

	@Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
	private OffsetDateTime creadoEn;

	public RagConsultaLog(Long usuarioId, Long proyectoId, String tipoConsulta, String prompt, String respuesta) {
		this.usuarioId = usuarioId;
		this.proyectoId = proyectoId;
		this.tipoConsulta = tipoConsulta;
		this.prompt = prompt;
		this.respuesta = respuesta;
	}
}
