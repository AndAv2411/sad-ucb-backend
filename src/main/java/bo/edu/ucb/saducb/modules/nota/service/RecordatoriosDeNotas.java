package bo.edu.ucb.saducb.modules.nota.service;

import bo.edu.ucb.saducb.common.FechasRazonables;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.nota.entity.NotaSubfase;
import bo.edu.ucb.saducb.modules.nota.repository.NotaSubfaseRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los recordatorios de la fecha límite de las notas (V50, pedido del autor del 2026-10-06): a quien recibe una nota
 * abierta con fecha le llega un aviso a la campana **un día antes** («vence mañana») y **el mismo día** («vence hoy»).
 * Para todas las notas con fecha, personales o no.
 *
 * <p>No hay tareas programadas: en Cloud Run el trabajo en segundo plano se queda sin CPU (decisión del 2026-09-11).
 * Se generan cuando la persona abre la aplicación —{@code GET /dashboard}, que la campana pide en cualquier pantalla—,
 * antes de contar sus avisos sin leer. Si un día no entra, ese día no le llega; para el trabajo de un encargo
 * académico alcanza. Cada recordatorio se manda una sola vez ({@code recordada_antes_en}, {@code recordada_dia_en}); si
 * la fecha cambia, se vuelven a mandar. Una vencida no se recuerda: la pantalla ya la marca.
 */
@Service
public class RecordatoriosDeNotas {

	private final NotaSubfaseRepository notaRepository;
	private final FaseRepository faseRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final NotificacionService notificacionService;

	public RecordatoriosDeNotas(
			NotaSubfaseRepository notaRepository,
			FaseRepository faseRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			NotificacionService notificacionService) {
		this.notaRepository = notaRepository;
		this.faseRepository = faseRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.notificacionService = notificacionService;
	}

	/** Manda los que le tocan hoy a esta persona. Devuelve cuántos mandó. */
	@Transactional
	public int recordar(Long usuarioId) {
		LocalDate hoy = FechasRazonables.hoy();
		LocalDate manana = hoy.plusDays(1);
		int mandados = 0;
		for (NotaSubfase n : notaRepository.findByDestinatarioIdAndListaEnIsNullAndFechaLimiteBetween(usuarioId, hoy, manana)) {
			boolean venceHoy = n.getFechaLimite().equals(hoy);
			if (venceHoy ? n.getRecordadaDiaEn() != null : n.getRecordadaAntesEn() != null) {
				continue;
			}
			Fase fase = faseRepository.findById(n.getFaseId()).orElse(null);
			// Quien dejó el proyecto ya no tiene que hacer sus tareas de ahí.
			if (fase == null || !proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(fase.getProyectoId(), usuarioId)) {
				continue;
			}
			// Primero se toma la fila; si otra petición ya la tomó, no se avisa (ver el repositorio).
			OffsetDateTime ahora = OffsetDateTime.now();
			int tomada = venceHoy
					? notaRepository.tomarRecordatorioDia(n.getId(), ahora)
					: notaRepository.tomarRecordatorioAntes(n.getId(), ahora);
			if (tomada != 1) {
				continue;
			}
			notificacionService.notificarDelSistema(
					usuarioId,
					fase.getProyectoId(),
					fase.getId(),
					"Recordatorio: tu pendiente «" + NotaSubfaseService.recortar(n.getTexto()) + "» vence "
							+ (venceHoy ? "hoy" : "mañana") + " (sub-fase " + fase.getCodigo() + ").");
			mandados++;
		}
		return mandados;
	}
}
