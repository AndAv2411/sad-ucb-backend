package bo.edu.ucb.saducb.modules.mpa.service;

import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.mpa.dto.MpaResponse;
import bo.edu.ucb.saducb.modules.mpa.entity.Mpa;
import bo.edu.ucb.saducb.modules.mpa.repository.MpaRepository;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MpaService {

	private final MpaRepository mpaRepository;
	private final FaseService faseService;
	private final EvidenciaService evidenciaService;

	public MpaService(MpaRepository mpaRepository, FaseService faseService, EvidenciaService evidenciaService) {
		this.mpaRepository = mpaRepository;
		this.faseService = faseService;
		this.evidenciaService = evidenciaService;
	}

	@Transactional(readOnly = true)
	public MpaResponse obtenerEstado(Long faseId) {
		return mpaRepository
				.findByFaseId(faseId)
				.map(m -> new MpaResponse(m.isBloqueado(), m.getFechaBloqueo()))
				.orElseGet(MpaResponse::vacio);
	}

	@Transactional
	public MpaResponse subirFinal(Long faseId, MultipartFile archivo, Long usuarioId) {
		faseService.validarNoAprobada(faseId);
		evidenciaService.subir(archivo, faseId, ContextoEvidencia.MPA_FINAL, null, usuarioId);

		Mpa mpa = mpaRepository.findByFaseId(faseId).orElseGet(() -> {
			Mpa nuevo = new Mpa();
			nuevo.setFaseId(faseId);
			return nuevo;
		});
		mpa.setBloqueado(true);
		mpa.setFechaBloqueo(OffsetDateTime.now());
		mpaRepository.save(mpa);
		return new MpaResponse(mpa.isBloqueado(), mpa.getFechaBloqueo());
	}
}
