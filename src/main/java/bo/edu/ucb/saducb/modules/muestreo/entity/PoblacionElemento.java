package bo.edu.ucb.saducb.modules.muestreo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

	/**
	 * El número de registro de IDEA (V39): la posición en el orden en que se importó, de 1 a N. Es lo que fija el
	 * rango del sorteo y lo que lo hace reproducible.
	 */
	@Column(name = "posicion", nullable = false)
	private Integer posicion;

	/** El n.º que traía el Excel (su columna de número, o la fila de la hoja): para ubicar el registro en el archivo. */
	@Column(name = "numero_fila", nullable = false)
	private Long numeroFila;

	@Column(name = "codigo", length = 50)
	private String codigo;

	@Column(name = "cliente", length = 200)
	private String cliente;

	/** Opcional desde V39: no todos los registros de una población tienen saldo. */
	@Column(name = "saldo", precision = 16, scale = 2)
	private BigDecimal saldo;

	@Column(name = "candidato_ia", nullable = false)
	private boolean candidatoIa = false;

	/** Partida específica: la eligió el auditor, se examina entera y no entra al sorteo. */
	@Column(name = "seleccionado", nullable = false)
	private boolean seleccionado = false;

	/**
	 * La fila completa del Excel (V42), una entrada por columna de {@code Muestreo.columnasPoblacion}: número o texto
	 * tal como se ve, {@code null} si estaba vacía. {@code null} entero en las poblaciones importadas antes.
	 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "datos")
	private List<Object> datos;

	public PoblacionElemento(
			Long muestreoId, Integer posicion, Long numeroFila, String codigo, String cliente, BigDecimal saldo) {
		this.muestreoId = muestreoId;
		this.posicion = posicion;
		this.numeroFila = numeroFila;
		this.codigo = codigo;
		this.cliente = cliente;
		this.saldo = saldo;
	}
}
