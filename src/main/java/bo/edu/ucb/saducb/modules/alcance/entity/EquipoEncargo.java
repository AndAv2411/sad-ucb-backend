package bo.edu.ucb.saducb.modules.alcance.entity;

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
@Table(name = "equipo_encargo")
@Getter
@Setter
@NoArgsConstructor
public class EquipoEncargo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "alcance_objetivo_id", nullable = false)
	private Long alcanceObjetivoId;

	@Column(name = "nombre", nullable = false, length = 150)
	private String nombre;

	@Column(name = "cargo", length = 100)
	private String cargo;

	@Column(name = "responsabilidad", length = 255)
	private String responsabilidad;

	@Column(name = "orden", nullable = false)
	private short orden;

	public EquipoEncargo(Long alcanceObjetivoId, String nombre, String cargo, String responsabilidad, short orden) {
		this.alcanceObjetivoId = alcanceObjetivoId;
		this.nombre = nombre;
		this.cargo = cargo;
		this.responsabilidad = responsabilidad;
		this.orden = orden;
	}
}
