package bo.edu.ucb.saducb.modules.muestreo.entity;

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

@Entity
@Table(name = "poblacion_elemento")
@Getter
@Setter
@NoArgsConstructor
public class PoblacionElemento {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "muestreo_id", nullable = false)
	private Long muestreoId;

	@Column(name = "numero_fila", nullable = false)
	private Integer numeroFila;

	@Column(name = "codigo", length = 50)
	private String codigo;

	@Column(name = "cliente", length = 200)
	private String cliente;

	@Column(name = "saldo", precision = 16, scale = 2)
	private BigDecimal saldo;

	@Column(name = "candidato_ia", nullable = false)
	private boolean candidatoIa = false;

	@Column(name = "seleccionado", nullable = false)
	private boolean seleccionado = false;

	public PoblacionElemento(Long muestreoId, Integer numeroFila, String codigo, String cliente, BigDecimal saldo) {
		this.muestreoId = muestreoId;
		this.numeroFila = numeroFila;
		this.codigo = codigo;
		this.cliente = cliente;
		this.saldo = saldo;
	}
}
