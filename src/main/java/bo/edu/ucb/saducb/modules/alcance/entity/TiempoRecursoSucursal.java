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
@Table(name = "tiempo_recurso_sucursal")
@Getter
@Setter
@NoArgsConstructor
public class TiempoRecursoSucursal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "tiempo_recurso_id", nullable = false)
	private Long tiempoRecursoId;

	@Column(name = "nombre_sucursal", nullable = false, length = 150)
	private String nombreSucursal;

	@Column(name = "orden", nullable = false)
	private short orden;

	public TiempoRecursoSucursal(Long tiempoRecursoId, String nombreSucursal, short orden) {
		this.tiempoRecursoId = tiempoRecursoId;
		this.nombreSucursal = nombreSucursal;
		this.orden = orden;
	}
}
