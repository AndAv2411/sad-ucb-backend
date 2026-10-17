package bo.edu.ucb.saducb.modules.proyecto.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas unitarias de la matriz de permisos por rol dentro de un proyecto (V37 y la decisión del autor de que el socio
 * también revise): quién revisa de oficio, quién puede revisar, quién aprueba, quién es operativo y quién dirige el
 * encargo; y el nombre del rol como se lee en pantalla.
 */
class RolProyectoTest {

	@ParameterizedTest(name = "{0}: revisor de oficio {1}, revisa {2}, aprueba {3}, operativo {4}, dirige {5}")
	@CsvSource({
		"SOCIO,      false, true,  true,  false, true,  Socio",
		"GERENTE,    true,  true,  false, false, true,  Gerente",
		"SUPERVISOR, true,  true,  false, false, true,  Supervisor",
		"SENIOR,     false, false, false, true,  false, Senior",
		"JUNIOR,     false, false, false, true,  false, Junior",
	})
	void matrizDePermisos(
			RolProyecto rol, boolean revisorDeOficio, boolean revisa, boolean aprueba, boolean operativo,
			boolean dirige, String etiqueta) {
		assertThat(rol.esRevisor()).isEqualTo(revisorDeOficio);
		assertThat(rol.puedeRevisar()).isEqualTo(revisa);
		assertThat(rol.esSocio()).isEqualTo(aprueba);
		assertThat(rol.esOperativo()).isEqualTo(operativo);
		assertThat(rol.esDireccion()).isEqualTo(dirige);
		assertThat(rol.etiqueta()).isEqualTo(etiqueta);
	}
}
