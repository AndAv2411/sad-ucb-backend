package bo.edu.ucb.saducb.modules.hallazgo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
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

	/** V67: opcional. */
	@Enumerated(EnumType.STRING)
	@Column(name = "impacto", length = 5)
	private ImpactoHallazgo impacto;

	/** V67: si el hallazgo es una debilidad de control interno. */
	@Column(name = "debilidad_control_interno", nullable = false)
	private boolean debilidadControlInterno;

	/** La revisión (V64, P5): gerente, supervisor o socio lo aceptan o lo rechazan con motivo. */
	@Enumerated(EnumType.STRING)
	@Column(name = "estado", nullable = false, length = 10)
	private EstadoHallazgo estado = EstadoHallazgo.PENDIENTE;

	@Column(name = "motivo_rechazo")
	private String motivoRechazo;

	@Column(name = "revisado_por")
	private Long revisadoPor;

	@Column(name = "revisado_en")
	private OffsetDateTime revisadoEn;

	@Column(name = "creado_por", nullable = false)
	private Long creadoPor;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	/** Vuelve a esperar la revisión: la anterior era sobre otro texto. */
	public void volverAPendiente() {
		estado = EstadoHallazgo.PENDIENTE;
		motivoRechazo = null;
		revisadoPor = null;
		revisadoEn = null;
	}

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
