package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Inserta una población entera en lotes, por JDBC.
 *
 * <p>Con {@code saveAll} de JPA cada registro era un INSERT aparte —la clave es IDENTITY, así que Hibernate no los
 * agrupa—: medido el 2026-10-01, una población de 50.000 registros tardaba <b>52 segundos</b> en importarse. En lotes de
 * mil, unos pocos.
 */
@Repository
public class PoblacionElementoLotes {

	private static final int TAMANO_LOTE = 1000;
	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final String INSERT = "INSERT INTO poblacion_elemento "
			+ "(muestreo_id, posicion, numero_fila, codigo, cliente, saldo, candidato_ia, seleccionado, datos) "
			+ "VALUES (?, ?, ?, ?, ?, ?, false, false, CAST(? AS jsonb))";

	private final JdbcTemplate jdbcTemplate;

	public PoblacionElementoLotes(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	/** Los registros en el orden recibido: la posición (1..N) es su lugar en la lista. */
	public void insertar(Long muestreoId, List<FilaPoblacionDto> filas) {
		for (int desde = 0; desde < filas.size(); desde += TAMANO_LOTE) {
			int inicio = desde;
			int cantidad = Math.min(TAMANO_LOTE, filas.size() - desde);
			// Por índice y no por elemento: dos filas idénticas del Excel son dos registros, con su posición cada una.
			jdbcTemplate.batchUpdate(INSERT, new BatchPreparedStatementSetter() {
				@Override
				public void setValues(PreparedStatement ps, int i) throws SQLException {
					FilaPoblacionDto f = filas.get(inicio + i);
					ps.setLong(1, muestreoId);
					ps.setInt(2, inicio + i + 1);
					ps.setLong(3, f.numeroFila());
					ps.setString(4, f.codigo());
					ps.setString(5, f.cliente());
					if (f.saldo() == null) {
						ps.setNull(6, Types.NUMERIC);
					} else {
						ps.setBigDecimal(6, f.saldo());
					}
					ps.setString(7, f.datos() == null ? null : JSON.writeValueAsString(f.datos()));
				}

				@Override
				public int getBatchSize() {
					return cantidad;
				}
			});
		}
	}
}
