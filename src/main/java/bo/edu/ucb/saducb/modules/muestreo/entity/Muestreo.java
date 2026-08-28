package bo.edu.ucb.saducb.modules.muestreo.entity;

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
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "muestreo")
@Getter
@Setter
public class Muestreo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	@Column(name = "poblacion_nombre", length = 150)
	private String poblacionNombre;

	@Column(name = "total_registros_poblacion")
	private Integer totalRegistrosPoblacion;

	@Column(name = "total_monto_poblacion", precision = 16, scale = 2)
	private BigDecimal totalMontoPoblacion;

	@Column(name = "valor_monetario_poblacion", precision = 16, scale = 2)
	private BigDecimal valorMonetarioPoblacion;

	@Column(name = "materialidad_ejecucion", precision = 14, scale = 2)
	private BigDecimal materialidadEjecucion;

	@Column(name = "factor_confianza", length = 20)
	private String factorConfianza;

	@Column(name = "justificacion_factor_confianza")
	private String justificacionFactorConfianza;

	@Column(name = "desviaciones_esperadas", length = 60)
	private String desviacionesEsperadas;

	@Enumerated(EnumType.STRING)
	@Column(name = "riesgo_incorreccion_material", length = 20)
	private RiesgoIncorreccionMaterial riesgoIncorreccionMaterial;

	@Column(name = "reduccion_riesgo_pruebas_controles", length = 60)
	private String reduccionRiesgoPruebasControles;

	@Column(name = "reduccion_riesgo_otros_procedimientos", length = 60)
	private String reduccionRiesgoOtrosProcedimientos;

	@Column(name = "intervalo_muestreo_calculado", precision = 16, scale = 2)
	private BigDecimal intervaloMuestreoCalculado;

	@Column(name = "tamano_muestra")
	private Integer tamanoMuestra;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	@PrePersist
	void alCrear() {
		if (actualizadoEn == null) {
			actualizadoEn = OffsetDateTime.now();
		}
	}
}
