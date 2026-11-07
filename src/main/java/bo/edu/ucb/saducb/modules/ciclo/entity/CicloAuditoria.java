package bo.edu.ucb.saducb.modules.ciclo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "ciclo_auditoria")
@Getter
@Setter
public class CicloAuditoria {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false)
	private Long proyectoId;

	@Column(name = "nombre", nullable = false, length = 150)
	private String nombre;

	@Column(name = "descripcion")
	private String descripcion;

	/** V70 (NIA 315): cómo funciona el proceso del ciclo, escrito en la 3.2 junto a su flujograma. */
	@Column(name = "narrativa_proceso")
	private String narrativaProceso;

	/** V70 (NIA 315): la prueba de recorrido de una transacción del ciclo. */
	@Column(name = "prueba_recorrido")
	private String pruebaRecorrido;

	/** V70: la versión de los dos textos para el bloqueo optimista; {@code null} mientras no se escribieron. */
	@Column(name = "entendimiento_actualizado_en")
	private OffsetDateTime entendimientoActualizadoEn;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@PrePersist
	void alCrear() {
		if (creadoEn == null) {
			creadoEn = OffsetDateTime.now();
		}
	}
}
