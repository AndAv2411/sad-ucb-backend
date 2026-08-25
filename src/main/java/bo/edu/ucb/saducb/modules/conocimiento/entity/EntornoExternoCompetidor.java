package bo.edu.ucb.saducb.modules.conocimiento.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "entorno_externo_competidor")
@Getter
@Setter
@NoArgsConstructor
public class EntornoExternoCompetidor {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "entorno_externo_id", nullable = false)
	private Long entornoExternoId;

	@Column(name = "razon_social", nullable = false, length = 200)
	private String razonSocial;

	@Column(name = "orden", nullable = false)
	private short orden;

	public EntornoExternoCompetidor(Long entornoExternoId, String razonSocial, short orden) {
		this.entornoExternoId = entornoExternoId;
		this.razonSocial = razonSocial;
		this.orden = orden;
	}
}
