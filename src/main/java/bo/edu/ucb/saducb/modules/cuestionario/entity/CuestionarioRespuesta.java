package bo.edu.ucb.saducb.modules.cuestionario.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * La respuesta a una pregunta del cuestionario de la 3.1 (V62, P7): una por pregunta, que es su clave. Solo se responden
 * las aprobadas; editar el texto de la pregunta la borra. Las reglas están en {@code LlenadoCuestionarioService}.
 */
@Entity
@Table(name = "cuestionario_respuesta")
@Getter
@Setter
public class CuestionarioRespuesta {

	@Id
	@Column(name = "pregunta_id")
	private Long preguntaId;

	@Column(name = "fase_id", nullable = false, updatable = false)
	private Long faseId;

	@Enumerated(EnumType.STRING)
	@Column(name = "respuesta", nullable = false, length = 10)
	private RespuestaCuestionario respuesta;

	@Column(name = "respondido_por", nullable = false)
	private Long respondidoPor;

	@Column(name = "respondido_en", nullable = false)
	private OffsetDateTime respondidoEn;
}
