package bo.edu.ucb.saducb.modules.fase.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "fase")
@Getter
@Setter
@NoArgsConstructor
public class Fase {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false)
	private Long proyectoId;

	@Column(name = "fase_padre", nullable = false)
	private Short fasePadre;

	@Column(name = "codigo", nullable = false, length = 4)
	private String codigo;

	@Column(name = "nombre", nullable = false, length = 150)
	private String nombre;

	@Column(name = "orden", nullable = false)
	private Short orden;

	@Enumerated(EnumType.STRING)
	@Column(name = "estado", length = 20)
	private EstadoFase estado;

	@Column(name = "preparado_por")
	private Long preparadoPor;

	@Column(name = "preparado_en")
	private OffsetDateTime preparadoEn;

	@Column(name = "revisado_por")
	private Long revisadoPor;

	@Column(name = "revisado_en")
	private OffsetDateTime revisadoEn;

	/** La tercera firma (V37): el SOCIO que aprobó. */
	@Column(name = "aprobado_por")
	private Long aprobadoPor;

	@Column(name = "aprobado_en")
	private OffsetDateTime aprobadoEn;

	/** Quien observó por última vez (V37; antes se guardaba en revisado_por). */
	@Column(name = "observado_por")
	private Long observadoPor;

	@Column(name = "observado_en")
	private OffsetDateTime observadoEn;

	@Column(name = "comentario_observacion")
	private String comentarioObservacion;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	public Fase(Long proyectoId, Short fasePadre, String codigo, String nombre, Short orden) {
		this.proyectoId = proyectoId;
		this.fasePadre = fasePadre;
		this.codigo = codigo;
		this.nombre = nombre;
		this.orden = orden;
	}

	@PrePersist
	void alCrear() {
		OffsetDateTime ahora = OffsetDateTime.now();
		creadoEn = ahora;
		actualizadoEn = ahora;
	}

	@PreUpdate
	void alActualizar() {
		actualizadoEn = OffsetDateTime.now();
	}
}
