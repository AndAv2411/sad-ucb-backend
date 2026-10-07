package bo.edu.ucb.saducb.modules.nota.repository;

import bo.edu.ucb.saducb.modules.nota.entity.NotaSubfase;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotaSubfaseRepository extends JpaRepository<NotaSubfase, Long> {

	/** Las de la sub-fase que esta persona escribió o recibió: nunca las de otros. */
	@Query("""
			SELECT n FROM NotaSubfase n
			WHERE n.faseId = :faseId AND (n.autorId = :usuarioId OR n.destinatarioId = :usuarioId)
			ORDER BY n.creadaEn DESC, n.id DESC""")
	List<NotaSubfase> visiblesEnFase(@Param("faseId") Long faseId, @Param("usuarioId") Long usuarioId);

	/** «Mis tareas»: las abiertas que recibió esta persona, en cualquier sub-fase. */
	List<NotaSubfase> findByDestinatarioIdAndListaEnIsNull(Long destinatarioId);

	/** Las abiertas de esta persona que vencen entre esas dos fechas: las candidatas a un recordatorio (V50). */
	List<NotaSubfase> findByDestinatarioIdAndListaEnIsNullAndFechaLimiteBetween(Long destinatarioId, LocalDate desde, LocalDate hasta);

	/*
	 * Toman el recordatorio, sin pasar por la entidad: así no cambia la versión de la nota y nadie que la esté editando
	 * se lleva un «Conflicto de edición» por un aviso del sistema. Son condicionales a propósito: con dos peticiones a la
	 * vez (dos pestañas), la segunda espera a que la primera confirme, vuelve a evaluar el WHERE y no actualiza nada. Se
	 * avisa solo si devolvieron 1: el que tomó la fila es el que manda el aviso, una sola vez.
	 */

	/** «Vence mañana». */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE NotaSubfase n SET n.recordadaAntesEn = :ahora WHERE n.id = :id AND n.recordadaAntesEn IS NULL")
	int tomarRecordatorioAntes(@Param("id") Long id, @Param("ahora") OffsetDateTime ahora);

	/** «Vence hoy». Cuenta también como el de la víspera: si no se entró ayer, no se manda tarde el de «mañana». */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			UPDATE NotaSubfase n SET n.recordadaDiaEn = :ahora, n.recordadaAntesEn = COALESCE(n.recordadaAntesEn, :ahora)
			WHERE n.id = :id AND n.recordadaDiaEn IS NULL""")
	int tomarRecordatorioDia(@Param("id") Long id, @Param("ahora") OffsetDateTime ahora);
}
