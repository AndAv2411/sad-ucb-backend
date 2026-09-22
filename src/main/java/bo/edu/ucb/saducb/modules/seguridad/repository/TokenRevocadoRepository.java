package bo.edu.ucb.saducb.modules.seguridad.repository;

import bo.edu.ucb.saducb.modules.seguridad.entity.TokenRevocado;
import java.time.OffsetDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TokenRevocadoRepository extends JpaRepository<TokenRevocado, Long> {

	boolean existsByTokenJti(String tokenJti);

	/**
	 * Borra las revocaciones de tokens que ya vencieron por su cuenta.
	 *
	 * <p><b>Por qué es seguro borrarlas:</b> a un token vencido lo rechaza igual la validación de la
	 * firma ({@code JwtService.validarYObtenerClaims}) antes de que nadie mire esta tabla. Su fila solo
	 * sirve mientras el token podría haber sido aceptado; pasado su {@code exp}, es peso muerto.
	 *
	 * <p>Es un borrado masivo ({@code @Modifying}) y no un {@code deleteBy...} derivado a propósito: el
	 * derivado carga cada entidad para borrarla una por una, y acá no hace falta mirar ninguna.
	 */
	@Modifying
	@Query("DELETE FROM TokenRevocado t WHERE t.expiraEn < :limite")
	int borrarVencidosAntesDe(OffsetDateTime limite);
}
