package bo.edu.ucb.saducb.modules.proyecto.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "proyecto_miembro")
@Getter
@Setter
@NoArgsConstructor
public class ProyectoMiembro {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false)
	private Long proyectoId;

	@Column(name = "usuario_id", nullable = false)
	private Long usuarioId;

	@Enumerated(EnumType.STRING)
	@Column(name = "rol", nullable = false, length = 20)
	private RolProyecto rol;

	/** V71: cuándo declaró su independencia respecto de la entidad auditada; {@code null}, pendiente. */
	@Column(name = "independencia_declarada_en")
	private OffsetDateTime independenciaDeclaradaEn;

	/** V71: la situación que informó al declarar, si la hay. */
	@Column(name = "independencia_situacion")
	private String independenciaSituacion;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	public ProyectoMiembro(Long proyectoId, Long usuarioId, RolProyecto rol) {
		this.proyectoId = proyectoId;
		this.usuarioId = usuarioId;
		this.rol = rol;
	}

	@PrePersist
	void alCrear() {
		creadoEn = OffsetDateTime.now();
	}
}
