package bo.edu.ucb.saducb.modules.flujograma.controller;

import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaResponse;
import bo.edu.ucb.saducb.modules.flujograma.dto.EntendimientoCicloRequest;
import bo.edu.ucb.saducb.modules.flujograma.dto.FlujogramaCicloResponse;
import bo.edu.ucb.saducb.modules.flujograma.dto.RevisarFlujogramaRequest;
import bo.edu.ucb.saducb.modules.flujograma.service.FlujogramaRevisionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(
		name = "Flujogramas por ciclo",
		description = "El flujograma de cada ciclo de la 3.2, que revisores y socio aprueban o rechazan con motivo (V63)")
@SecurityRequirement(name = "bearerAuth")
public class FlujogramaRevisionController {

	private final FlujogramaRevisionService revisionService;

	public FlujogramaRevisionController(FlujogramaRevisionService revisionService) {
		this.revisionService = revisionService;
	}

	@GetMapping("/api/v1/fases/{id}/flujogramas")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Los ciclos con flujogramas en la 3.2 y en qué está cada uno (V63)",
			description = "Por nombre de ciclo. estado: PENDIENTE (sin decisión, o tomada sobre otros archivos), APROBADO "
					+ "o RECHAZADO; la revisión solo viene si sigue valiendo. Los archivos sin ciclo no entran.")
	public List<FlujogramaCicloResponse> listar(@PathVariable Long id) {
		return revisionService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/flujogramas/{cicloId}/aprobar")
	@PreAuthorize("@proyectoSecurity.puedeRevisarFase(#id, authentication)")
	@Operation(
			summary = "Aprobar el flujograma de un ciclo (V63)",
			description = "Gerente, supervisor o socio. Body {evidenciaIds}: los flujogramas que se tienen a la vista; si "
					+ "no son los vigentes, 409 «Flujograma desactualizado». 409 con la 3.2 revisada o aprobada.")
	public FlujogramaCicloResponse aprobar(
			@PathVariable Long id, @PathVariable Long cicloId, @Valid @RequestBody RevisarFlujogramaRequest request) {
		return revisionService.aprobar(id, cicloId, request);
	}

	@PutMapping("/api/v1/fases/{id}/flujogramas/{cicloId}/entendimiento")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Guardar la narrativa del proceso y la prueba de recorrido de un ciclo (V70)",
			description = "Cualquier miembro, como los archivos. Body {narrativaProceso, pruebaRecorrido, version}. Si los "
					+ "textos cambian, la revisión del flujograma del ciclo vuelve a pendiente. 409 con la 3.2 revisada o "
					+ "aprobada, o con otra versión. Devuelve el ciclo.")
	public CicloAuditoriaResponse guardarEntendimiento(
			@PathVariable Long id, @PathVariable Long cicloId, @Valid @RequestBody EntendimientoCicloRequest request) {
		return revisionService.guardarEntendimiento(id, cicloId, request);
	}

	@PostMapping("/api/v1/fases/{id}/flujogramas/{cicloId}/rechazar")
	@PreAuthorize("@proyectoSecurity.puedeRevisarFase(#id, authentication)")
	@Operation(
			summary = "Rechazar el flujograma de un ciclo, con motivo (V63)",
			description = "Body {evidenciaIds, motivo}; sin motivo, 400. Le llega un aviso a quien subió los archivos.")
	public FlujogramaCicloResponse rechazar(
			@PathVariable Long id, @PathVariable Long cicloId, @Valid @RequestBody RevisarFlujogramaRequest request) {
		return revisionService.rechazar(id, cicloId, request);
	}
}
