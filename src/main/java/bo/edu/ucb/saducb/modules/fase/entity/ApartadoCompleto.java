package bo.edu.ucb.saducb.modules.fase.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * La marca de «Completo» de un apartado de una ficha de texto (V46, 2026-10-04): quién la puso, cuándo, y la huella
 * del contenido en ese momento. Se escribe con un upsert ({@code ApartadoCompletoRepository#marcar}); la entidad es
 * para leer.
 */
@Entity
@Table(name = "apartado_completo")
@Getter
@NoArgsConstructor
public class ApartadoCompleto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false)
	private Long faseId;

	@Column(name = "clave", nullable = false, length = 60)
	private String clave;

	@Column(name = "huella", nullable = false, length = 64)
	private String huella;

	@Column(name = "marcado_por", nullable = false)
	private Long marcadoPor;

	@Column(name = "marcado_en", nullable = false)
	private OffsetDateTime marcadoEn;
}
