package bo.edu.ucb.saducb.modules.seguridad.dto;

public record TokenResponse(String accessToken, String refreshToken, String tokenType) {

	public TokenResponse(String accessToken, String refreshToken) {
		this(accessToken, refreshToken, "Bearer");
	}
}
