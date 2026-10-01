package bo.edu.ucb.saducb.modules.riesgo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Una cuenta con materialidad específica (V30). El monto no se guarda: sale de la materialidad de desempeño, del
 * saldo y de la base, y se calcula al vuelo — ver {@code MaterialidadService.materialidadEspecifica}.
 */
@Entity
@Table(name = "materialidad_especifica")
@Getter
@Setter
@NoArgsConstructor
public class MaterialidadEspecifica {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "materialidad_id", nullable = false)
	private Long materialidadId;

	@Column(name = "cuenta", nullable = false, length = 200)
	private String cuenta;

	@Column(name = "saldo", nullable = false, precision = 16, scale = 2)
	private BigDecimal saldo;

	@Column(name = "orden", nullable = false)
	private short orden;

	/** Un dato que escribe el auditor (V35). No entra en el cálculo de la materialidad específica. */
	@Column(name = "resultado_normalizado", precision = 16, scale = 2)
	private BigDecimal resultadoNormalizado;

	public MaterialidadEspecifica(
			Long materialidadId, String cuenta, BigDecimal saldo, short orden, BigDecimal resultadoNormalizado) {
		this.materialidadId = materialidadId;
		this.cuenta = cuenta;
		this.saldo = saldo;
		this.orden = orden;
		this.resultadoNormalizado = resultadoNormalizado;
	}
}
