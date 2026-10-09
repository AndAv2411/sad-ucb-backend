package bo.edu.ucb.saducb.modules.cuestionario.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * Una pregunta del banco de control interno (V57): la mantiene el administrador y se copia a la 3.1. Las
 * reglas están en {@code BancoPreguntaService}.
 */
@Entity
@Table(name = "banco_pregunta")
@Getter
@Setter
public class BancoPregunta {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** La categoría que le pone el administrador («Ventas y cuentas por cobrar»), texto libre (V58). */
	@Column(name = "categoria", nullable = false, length = 200)
	private String categoria;

	@Column(name = "texto", nullable = false)
	private String texto;

	@Column(name = "creado_por", updatable = false)
	private Long creadoPor;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	@PrePersist
	void alCrear() {
		if (creadoEn == null) {
			creadoEn = OffsetDateTime.now();
		}
		if (actualizadoEn == null) {
			actualizadoEn = OffsetDateTime.now();
		}
	}
}
