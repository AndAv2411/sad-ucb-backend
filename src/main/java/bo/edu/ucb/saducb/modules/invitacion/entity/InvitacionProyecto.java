package bo.edu.ucb.saducb.modules.invitacion.entity;

import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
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
import lombok.Setter;

@Entity
@Table(name = "invitacion_proyecto")
@Getter
@Setter
public class InvitacionProyecto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false)
	private Long proyectoId;

	@Column(name = "invitado_por", nullable = false)
	private Long invitadoPor;

	@Column(name = "usuario_invitado_id", nullable = false)
	private Long usuarioInvitadoId;

	@Enumerated(EnumType.STRING)
	@Column(name = "rol_propuesto", nullable = false, length = 20)
	private RolProyecto rolPropuesto;

	@Enumerated(EnumType.STRING)
	@Column(name = "estado", nullable = false, length = 20)
	private EstadoInvitacion estado;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Column(name = "respondido_en")
	private OffsetDateTime respondidoEn;

	@PrePersist
	void alCrear() {
		creadoEn = OffsetDateTime.now();
		if (estado == null) {
			estado = EstadoInvitacion.PENDIENTE;
		}
	}
}
