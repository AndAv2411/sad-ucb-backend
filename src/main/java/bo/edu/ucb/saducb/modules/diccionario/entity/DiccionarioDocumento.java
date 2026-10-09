package bo.edu.ucb.saducb.modules.diccionario.entity;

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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "diccionario_documento")
@Getter
@Setter
public class DiccionarioDocumento {

	private static final Map<String, String> MIME_POR_EXTENSION = Map.of(
			"pdf", "application/pdf",
			"doc", "application/msword",
			"docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
			"xls", "application/vnd.ms-excel",
			"xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

	/** Formatos de los que el servicio de IA extrae el texto: PDF y Word .docx (no el .doc binario ni Excel). */
	private static final Set<String> MIME_ADMITIDOS_POR_IA = Set.of(
			"application/pdf",
			"application/vnd.openxmlformats-officedocument.wordprocessingml.document");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "categoria", length = 20, nullable = false)
	private CategoriaDiccionario categoria;

	@Column(name = "nombre", length = 200, nullable = false)
	private String nombre;

	/**
	 * La <b>sección</b> que agrupa el listado, no una descripción: el nombre de la columna es histórico. La
	 * descripción de texto libre es {@link #detalle} (V32).
	 */
	@Column(name = "descripcion")
	private String descripcion;

	/** Para qué sirve la entrada, en texto libre, para referencia (V32). */
	@Column(name = "detalle")
	private String detalle;

	@Column(name = "url_storage", length = 500, nullable = false)
	private String urlStorage;

	@Column(name = "tipo_mime", length = 100)
	private String tipoMime;

	@Column(name = "nombre_archivo_original", length = 255)
	private String nombreArchivoOriginal;

	@Column(name = "subido_por", nullable = false)
	private Long subidoPor;

	@Column(name = "subido_en", nullable = false, updatable = false)
	private OffsetDateTime subidoEn;

	/** Null si el documento no forma parte de la base de conocimiento de la IA. */
	@Enumerated(EnumType.STRING)
	@Column(name = "estado_ia", length = 20)
	private EstadoIndexacionIa estadoIa;

	/** Cuántos fragmentos tiene hoy en la base de la IA. */
	@Column(name = "fragmentos_ia")
	private Integer fragmentosIa;

	/**
	 * En qué sugerencias de la IA se consulta (V60): códigos de {@code UsoIa}. Vacía = en todas, también en las que se
	 * agreguen después.
	 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "usos_ia", nullable = false)
	private List<String> usosIa = new ArrayList<>();

	@PrePersist
	void alCrear() {
		if (subidoEn == null) {
			subidoEn = OffsetDateTime.now();
		}
	}

	/**
	 * El MIME real guardado al subir. Las filas DOCUMENTO anteriores a la columna tipo_mime (V8) no lo tienen:
	 * para esas se deduce de la extensión del nombre.
	 */
	public String tipoMimeEfectivo() {
		if (tipoMime != null) {
			return tipoMime;
		}
		int puntoIdx = nombre == null ? -1 : nombre.lastIndexOf('.');
		String extension = puntoIdx < 0 ? "" : nombre.substring(puntoIdx + 1).toLowerCase();
		return MIME_POR_EXTENSION.getOrDefault(extension, "application/octet-stream");
	}

	/** Si se puede incorporar a la base de conocimiento de la IA. */
	public boolean admiteIa() {
		return categoria == CategoriaDiccionario.DOCUMENTO && MIME_ADMITIDOS_POR_IA.contains(tipoMimeEfectivo());
	}
}
