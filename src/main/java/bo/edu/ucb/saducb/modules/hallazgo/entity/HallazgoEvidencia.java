package bo.edu.ucb.saducb.modules.hallazgo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un archivo de un hallazgo (V65, P6): subido al hallazgo (evidencia {@code HALLAZGO}) o vinculado desde una sub-fase.
 * Apunta a la versión que se eligió; al leerlo se muestra la vigente de su cadena ({@code HallazgoArchivoService}).
 */
@Entity
@Table(name = "hallazgo_evidencia")
@IdClass(HallazgoEvidencia.Clave.class)
@Getter
@Setter
public class HallazgoEvidencia {

	@Id
	@Column(name = "hallazgo_id")
	private Long hallazgoId;

	@Id
	@Column(name = "evidencia_id")
	private Long evidenciaId;

	@Column(name = "vinculado_por", nullable = false)
	private Long vinculadoPor;

	@Column(name = "vinculado_en", nullable = false)
	private OffsetDateTime vinculadoEn;

	@PrePersist
	void alCrear() {
		if (vinculadoEn == null) {
			vinculadoEn = OffsetDateTime.now();
		}
	}

	@Getter
	@Setter
	@NoArgsConstructor
	@EqualsAndHashCode
	public static class Clave implements Serializable {
		private Long hallazgoId;
		private Long evidenciaId;
	}
}
