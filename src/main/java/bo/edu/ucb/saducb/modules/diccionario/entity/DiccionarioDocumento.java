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
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "diccionario_documento")
@Getter
@Setter
public class DiccionarioDocumento {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "categoria", length = 20, nullable = false)
	private CategoriaDiccionario categoria;

	@Column(name = "nombre", length = 200, nullable = false)
	private String nombre;

	@Column(name = "descripcion")
	private String descripcion;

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

	@PrePersist
	void alCrear() {
		if (subidoEn == null) {
			subidoEn = OffsetDateTime.now();
		}
	}
}
