package bo.edu.ucb.saducb.modules.conocimiento.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "naturaleza_entidad")
@Getter
@Setter
public class NaturalezaEntidad {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	@Column(name = "actividad_principal")
	private String actividadPrincipal;

	@Column(name = "estructura_propiedad")
	private String estructuraPropiedad;

	@Column(name = "principales_clientes")
	private String principalesClientes;

	/** V69 (NIA 315): los sistemas de información de la entidad y su complejidad. */
	@Column(name = "entorno_ti")
	private String entornoTi;

	/** V69 (NIA 550): las partes relacionadas y sus transacciones con la entidad. */
	@Column(name = "partes_relacionadas")
	private String partesRelacionadas;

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
