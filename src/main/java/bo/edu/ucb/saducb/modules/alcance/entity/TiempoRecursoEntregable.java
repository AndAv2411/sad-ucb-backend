package bo.edu.ucb.saducb.modules.alcance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tiempo_recurso_entregable")
@Getter
@Setter
@NoArgsConstructor
public class TiempoRecursoEntregable {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "tiempo_recurso_id", nullable = false)
	private Long tiempoRecursoId;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_entregable", nullable = false, length = 40)
	private TipoEntregable tipoEntregable;

	public TiempoRecursoEntregable(Long tiempoRecursoId, TipoEntregable tipoEntregable) {
		this.tiempoRecursoId = tiempoRecursoId;
		this.tipoEntregable = tipoEntregable;
	}
}
