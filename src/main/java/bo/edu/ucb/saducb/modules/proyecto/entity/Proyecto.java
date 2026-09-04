package bo.edu.ucb.saducb.modules.proyecto.entity;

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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "proyecto")
@Getter
@Setter
public class Proyecto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "nombre", nullable = false, length = 200)
	private String nombre;

	@Column(name = "razon_social", nullable = false, length = 200)
	private String razonSocial;

	@Column(name = "fecha_inicio", nullable = false)
	private LocalDate fechaInicio;

	@Column(name = "fecha_fin", nullable = false)
	private LocalDate fechaFin;

	@Column(name = "horas_presupuestadas", precision = 8, scale = 2)
	private BigDecimal horasPresupuestadas;

	@Enumerated(EnumType.STRING)
	@Column(name = "moneda", nullable = false, length = 10)
	private Moneda moneda = Moneda.BOB;

	@Enumerated(EnumType.STRING)
	@Column(name = "estado", nullable = false, length = 20)
	private EstadoProyecto estado = EstadoProyecto.POR_INICIAR;

	// Período académico ("2026-1", "2026-2"). Nullable a nivel de columna (proyectos previos a este
	// concepto no pertenecen a ninguna cohorte); obligatorio de acá en adelante vía
	// ProyectoCreateRequest. Formato validado en el CHECK de la migración V10 y en @Pattern del DTO.
	@Column(name = "periodo", length = 10)
	private String periodo;

	@Column(name = "creado_por", nullable = false)
	private Long creadoPor;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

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
