package bo.edu.ucb.saducb.modules.seguridad.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Genera la contraseña temporal que un ADMINISTRADOR le entrega a un usuario al restablecerle el
 * acceso (ver {@link UsuarioService#resetearPassword}).
 *
 * <p><b>Está pensada para dictarse</b>, no para recordarse: el administrador se la va a pasar a la
 * persona por teléfono, por WhatsApp o en un papel, porque el sistema no manda correos. De ahí las
 * dos decisiones que la separan de una contraseña cualquiera:
 *
 * <ul>
 *   <li><b>Alfabeto sin caracteres que se confunden al dictar o al copiar a mano</b>: fuera la ele
 *       minúscula y el uno, la o y el cero, la i. "Es ele o i" es la discusión que arruina un
 *       restablecimiento de acceso.
 *   <li><b>Tres grupos de cuatro separados por guiones</b> ({@code kfru-3mqp-7xtz}): se lee y se
 *       transcribe de a pedazos. Los guiones no molestan a bcrypt ni a la política de la API.
 * </ul>
 *
 * <p>Cumple {@code @PasswordSegura} <b>por construcción</b>: coloca a propósito una letra y un
 * dígito en dos posiciones distintas antes de rellenar el resto. No hay reintentos ni "genero y si
 * no cumple, repito" — un bucle así sería una garantía estadística donde se puede tener una
 * garantía estructural, y además habría que razonar sobre si termina.
 *
 * <p>Entropía: 12 posiciones sobre un alfabeto de 30 son unos 59 bits, de sobra para un secreto que
 * vive el rato que tarda la persona en entrar y definir el suyo.
 */
@Component
public class GeneradorPasswordTemporal {

	/** Sin l, o, i (se confunden con 1 y 0) ni sus mayúsculas: todo va en minúscula. */
	private static final String LETRAS = "abcdefghjkmnpqrstuvwxyz";

	/** Sin 0 ni 1, por lo mismo. */
	private static final String DIGITOS = "23456789";

	private static final String ALFABETO = LETRAS + DIGITOS;

	private static final int LARGO = 12;
	private static final int TAMANO_GRUPO = 4;

	private final SecureRandom aleatorio = new SecureRandom();

	/** Una contraseña nueva, con la forma {@code xxxx-xxxx-xxxx}. */
	public String generar() {
		List<Character> caracteres = new ArrayList<>(LARGO);
		// Primero lo que la política exige, para que esté garantizado y no dependa del azar.
		caracteres.add(unoDe(LETRAS));
		caracteres.add(unoDe(DIGITOS));
		while (caracteres.size() < LARGO) {
			caracteres.add(unoDe(ALFABETO));
		}
		// Barajado de Fisher-Yates: si no, la letra y el dígito obligatorios caerían siempre en las
		// dos primeras posiciones y el patrón sería predecible.
		for (int i = caracteres.size() - 1; i > 0; i--) {
			int j = aleatorio.nextInt(i + 1);
			Character intercambio = caracteres.get(i);
			caracteres.set(i, caracteres.get(j));
			caracteres.set(j, intercambio);
		}

		StringBuilder password = new StringBuilder(LARGO + LARGO / TAMANO_GRUPO);
		for (int i = 0; i < caracteres.size(); i++) {
			if (i > 0 && i % TAMANO_GRUPO == 0) {
				password.append('-');
			}
			password.append(caracteres.get(i));
		}
		return password.toString();
	}

	private char unoDe(String fuente) {
		return fuente.charAt(aleatorio.nextInt(fuente.length()));
	}
}
