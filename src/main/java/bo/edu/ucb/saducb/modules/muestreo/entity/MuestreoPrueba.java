package bo.edu.ucb.saducb.modules.muestreo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * El sorteo de prueba de un muestreo (V47, B6): una semilla distinta de la principal —o la misma, para comprobar que
 * se reproduce— sin tocar la muestra. Uno por muestreo: la siguiente prueba lo reemplaza.
 */
@Entity
@Table(name = "muestreo_prueba")
@Getter
@Setter
@NoArgsConstructor
public class MuestreoPrueba {

	@Id
	@Column(name = "muestreo_id")
	private Long muestreoId;

	@Column(name = "semilla", nullable = false)
	private Long semilla;

	/** Los números de registro sorteados, en el orden del resultado (con repeticiones si se permiten duplicados). */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "posiciones", nullable = false)
	private List<Integer> posiciones;

	@Column(name = "ejecutado_en", nullable = false)
	private OffsetDateTime ejecutadoEn;

	public MuestreoPrueba(Long muestreoId, Long semilla, List<Integer> posiciones, OffsetDateTime ejecutadoEn) {
		this.muestreoId = muestreoId;
		this.semilla = semilla;
		this.posiciones = posiciones;
		this.ejecutadoEn = ejecutadoEn;
	}
}
