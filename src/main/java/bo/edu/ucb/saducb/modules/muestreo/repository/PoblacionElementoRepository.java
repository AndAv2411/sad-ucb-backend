package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PoblacionElementoRepository extends JpaRepository<PoblacionElemento, Long> {

	Page<PoblacionElemento> findByMuestreoIdOrderByNumeroFila(Long muestreoId, Pageable pageable);

	List<PoblacionElemento> findByMuestreoIdOrderByNumeroFila(Long muestreoId);

	void deleteByMuestreoId(Long muestreoId);

	long countByMuestreoId(Long muestreoId);

	/**
	 * Suma de los saldos positivos, separando las partidas especificas del resto. Solo positivos: el MUM muestrea
	 * unidades monetarias deudoras, y los saldos negativos o en cero se revisan aparte (ver PoblacionResumenResponse).
	 */
	@Query("""
			select coalesce(sum(p.saldo), 0)
			from PoblacionElemento p
			where p.muestreoId = :muestreoId and p.saldo > 0 and p.seleccionado = :seleccionado""")
	BigDecimal sumarSaldosPositivos(@Param("muestreoId") Long muestreoId, @Param("seleccionado") boolean seleccionado);
}
