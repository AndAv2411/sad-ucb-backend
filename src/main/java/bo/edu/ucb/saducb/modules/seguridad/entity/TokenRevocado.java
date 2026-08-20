package bo.edu.ucb.saducb.modules.seguridad.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "token_revocado")
@Getter
@Setter
@NoArgsConstructor
public class TokenRevocado {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false)
	private Long usuarioId;

	@Column(name = "token_jti", nullable = false, unique = true, length = 255)
	private String tokenJti;

	@Column(name = "revocado_en", nullable = false)
	private OffsetDateTime revocadoEn;

	@Column(name = "expira_en", nullable = false)
	private OffsetDateTime expiraEn;

	public TokenRevocado(Long usuarioId, String tokenJti, OffsetDateTime expiraEn) {
		this.usuarioId = usuarioId;
		this.tokenJti = tokenJti;
		this.expiraEn = expiraEn;
		this.revocadoEn = OffsetDateTime.now();
	}
}
