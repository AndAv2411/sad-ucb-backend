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

	/** El número de registro de IDEA: la posición en la población (V39). */
	@Column(name = "posicion")
	private Integer posicion;

	/** El n.º que traía el Excel, para ubicarlo en el archivo. */
	@Column(name = "numero_registro")
	private Integer numeroRegistro;

	@Column(name = "codigo", length = 50)
	private String codigo;

	@Column(name = "cliente", length = 200)
	private String cliente;

	@Column(name = "saldo", precision = 16, scale = 2)
	private BigDecimal saldo;

	/** Copia el registro tal como está en la población: la muestra no cambia si después se reimporta otra. */
	public MuestreoElemento(Long muestreoId, TipoMuestreoElemento tipo, PoblacionElemento registro) {
		this.muestreoId = muestreoId;
		this.tipo = tipo;
		this.posicion = registro.getPosicion();
		this.numeroRegistro = registro.getNumeroFila();
		this.codigo = registro.getCodigo();
		this.cliente = registro.getCliente();
		this.saldo = registro.getSaldo();
	}
}
