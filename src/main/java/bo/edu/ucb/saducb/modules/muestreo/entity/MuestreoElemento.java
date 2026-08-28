package bo.edu.ucb.saducb.modules.muestreo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "muestreo_elemento")
@Getter
@Setter
@NoArgsConstructor
public class MuestreoElemento {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "muestreo_id", nullable = false)
	private Long muestreoId;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo", length = 20, nullable = false)
	private TipoMuestreoElemento tipo;

	@Column(name = "numero_registro")
	private Integer numeroRegistro;

	@Column(name = "cliente", length = 200)
	private String cliente;

	@Column(name = "saldo", precision = 16, scale = 2)
	private BigDecimal saldo;

	public MuestreoElemento(Long muestreoId, TipoMuestreoElemento tipo, Integer numeroRegistro, String cliente, BigDecimal saldo) {
		this.muestreoId = muestreoId;
		this.tipo = tipo;
		this.numeroRegistro = numeroRegistro;
		this.cliente = cliente;
		this.saldo = saldo;
	}
}
