package bo.edu.ucb.saducb.modules.nota.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Una vuelta de una tarea (V51): la devolvieron o la reasignaron, quién, a quién, por qué y cuándo. Solo se agrega. */
@Entity
@Table(name = "nota_evento")
@Getter
@NoArgsConstructor
public class NotaEvento {

	public enum Tipo {
		/** Estaba lista y quien la escribió la volvió a «Pendiente», con motivo. */
		DEVUELTA,
		/** Pasó a otra persona. */
		REASIGNADA
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "nota_id", nullable = false)
	private Long notaId;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo", nullable = false, length = 20)
	private Tipo tipo;

	@Column(name = "motivo")
	private String motivo;

	/** Quién la tenía. */
	@Column(name = "de_id", nullable = false)
	private Long deId;

	/** Quién la tiene después (el mismo, si solo se devolvió). */
	@Column(name = "a_id", nullable = false)
	private Long aId;

	@Column(name = "actor_id", nullable = false)
	private Long actorId;

	@Column(name = "creado_en", nullable = false)
	private OffsetDateTime creadoEn;

	public NotaEvento(Long notaId, Tipo tipo, String motivo, Long deId, Long aId, Long actorId) {
		this.notaId = notaId;
		this.tipo = tipo;
		this.motivo = motivo;
		this.deId = deId;
		this.aId = aId;
		this.actorId = actorId;
	}

	@PrePersist
	void alCrear() {
		if (creadoEn == null) {
			creadoEn = OffsetDateTime.now();
		}
	}
}
