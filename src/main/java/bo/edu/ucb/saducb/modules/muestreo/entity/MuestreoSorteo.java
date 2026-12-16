package bo.edu.ucb.saducb.modules.muestreo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un sorteo del historial de un muestreo (V75, sugerencia del tribunal): cada «Sortear» y cada sorteo de prueba, con
 * los parámetros copiados tal como estaban, para que el revisor vea cuántas veces se sorteó y con qué semillas. No se
 * borra al volver a sortear ni al cambiar un parámetro.
 */
@Entity
@Table(name = "muestreo_sorteo")
@Getter
@Setter
@NoArgsConstructor
public class MuestreoSorteo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "muestreo_id", nullable = false)
	private Long muestreoId;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo", length = 20, nullable = false)
	private TipoSorteo tipo;

	@Column(name = "semilla", nullable = false)
	private Long semilla;

	@Column(name = "tamano_muestra", nullable = false)
	private Integer tamanoMuestra;

	@Column(name = "registro_desde", nullable = false)
	private Integer registroDesde;

	@Column(name = "registro_hasta", nullable = false)
	private Integer registroHasta;

	@Column(name = "permitir_duplicados", nullable = false)
	private boolean permitirDuplicados;

	@Column(name = "partidas_especificas", nullable = false)
	private Integer partidasEspecificas;

	@Column(name = "registros_poblacion", nullable = false)
	private Integer registrosPoblacion;

	/** Los números de registro sorteados, en el orden del resultado (con repeticiones si se permiten duplicados). */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "posiciones", nullable = false)
	private List<Integer> posiciones;

	/** La justificación del tamaño al sortear; en una prueba, la que había entonces (puede faltar). */
	@Column(name = "justificacion")
	private String justificacion;

	@Column(name = "usuario_id")
	private Long usuarioId;

	@Column(name = "ejecutado_en", nullable = false)
	private OffsetDateTime ejecutadoEn;
}
