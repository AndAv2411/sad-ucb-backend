package bo.edu.ucb.saducb.modules.hallazgo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "hallazgo")
@Getter
@Setter
public class Hallazgo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false)
	private Long proyectoId;

	@Column(name = "condicion")
	private String condicion;

	@Column(name = "criterio")
	private String criterio;

	@Column(name = "causa")
	private String causa;

	@Column(name = "efecto")
	private String efecto;

	@Column(name = "recomendacion")
	private String recomendacion;

	@Column(name = "creado_por", nullable = false)
	private Long creadoPor;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@PrePersist
	void alCrear() {
		if (creadoEn == null) {
			creadoEn = OffsetDateTime.now();
		}
	}
}
