package bo.edu.ucb.saducb.modules.evidencia.entity;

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
@Table(name = "evidencia")
@Getter
@Setter
public class Evidencia {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false)
	private Long proyectoId;

	@Column(name = "fase_id")
	private Long faseId;

	@Column(name = "ciclo_id")
	private Long cicloId;

	@Column(name = "contexto", nullable = false, length = 40)
	private ContextoEvidencia contexto;

	@Column(name = "nombre_archivo", nullable = false, length = 255)
	private String nombreArchivo;

	@Column(name = "url_storage", nullable = false, length = 500)
	private String urlStorage;

	@Column(name = "descripcion", length = 500)
	private String descripcion;

	@Column(name = "tipo_mime", length = 100)
	private String tipoMime;

	@Column(name = "tamano_bytes")
	private Long tamanoBytes;

	@Column(name = "subido_por", nullable = false)
	private Long subidoPor;

	@Column(name = "subido_en", nullable = false, updatable = false)
	private OffsetDateTime subidoEn;

	/** {@code null} = vigente. No nulo = borrado lógico: el archivo sigue en el storage (V28). */
	@Column(name = "eliminado_en")
	private OffsetDateTime eliminadoEn;

	@Column(name = "eliminado_por")
	private Long eliminadoPor;

	/** 1 para el archivo original; cada versión nueva suma uno (V38). */
	@Column(name = "version", nullable = false)
	private short version = 1;

	/** La versión que esta reemplaza; {@code null} en la original. */
	@Column(name = "anterior_id")
	private Long anteriorId;

	/** No nulo: hay una versión más nueva. Deja de listarse, pero se descarga desde el historial. */
	@Column(name = "reemplazada_en")
	private OffsetDateTime reemplazadaEn;

	@PrePersist
	void alCrear() {
		subidoEn = OffsetDateTime.now();
	}
}
