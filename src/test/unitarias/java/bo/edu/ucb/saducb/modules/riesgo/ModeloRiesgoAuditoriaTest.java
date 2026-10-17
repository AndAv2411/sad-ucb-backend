package bo.edu.ucb.saducb.modules.riesgo;

import static bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo.ALTO;
import static bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo.BAJO;
import static bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo.MODERADO;
import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.service.ModeloRiesgoAuditoria;
import org.junit.jupiter.api.Test;

/**
 * El modelo de riesgo de auditoría (2026-09-17). Sin Spring: son funciones puras.
 *
 * Los mismos nueve pares están pinchados en `src/lib/__tests__/riesgo.spec.ts` del frontend, que tiene su propia
 * copia de la tabla: si alguna de las dos cambia sin la otra, una de las dos suites falla.
 */
class ModeloRiesgoAuditoriaTest {

	// El riesgo inherente sale del mapa de calor: mismos cortes que las bandas (1-5, 6-12, 15-25).
	@Test
	void inherenteSaleDeLaPuntuacion() {
		assertThat(ModeloRiesgoAuditoria.inherenteDe((short) 1)).isEqualTo(BAJO);
		assertThat(ModeloRiesgoAuditoria.inherenteDe((short) 5)).isEqualTo(BAJO);
		assertThat(ModeloRiesgoAuditoria.inherenteDe((short) 6)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.inherenteDe((short) 12)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.inherenteDe((short) 15)).isEqualTo(ALTO);
		assertThat(ModeloRiesgoAuditoria.inherenteDe((short) 25)).isEqualTo(ALTO);
	}

	// Un riesgo anotado pero todavía sin puntuar no tiene nivel: no se inventa uno.
	@Test
	void sinPuntuacionNoHayInherente() {
		assertThat(ModeloRiesgoAuditoria.inherenteDe(null)).isNull();
	}

	// Los nueve casos de la matriz, uno por uno: es criterio de auditoría, no una cuenta.
	@Test
	void matrizDeIncorreccionMaterial() {
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(ALTO, ALTO)).isEqualTo(ALTO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(ALTO, MODERADO)).isEqualTo(ALTO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(ALTO, BAJO)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(MODERADO, ALTO)).isEqualTo(ALTO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(MODERADO, MODERADO)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(MODERADO, BAJO)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(BAJO, ALTO)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(BAJO, MODERADO)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(BAJO, BAJO)).isEqualTo(BAJO);
	}

	// Un control fuerte sobre un riesgo inherente alto baja un escalón, nunca dos: el control no elimina
	// el riesgo inherente (NIA 315) y un riesgo significativo exige respuesta sustantiva igual (NIA 330).
	@Test
	void unControlFuerteNoAnulaUnRiesgoInherenteAlto() {
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(ALTO, BAJO)).isNotEqualTo(BAJO);
	}

	// Inherente y control pesan lo mismo: la matriz es simétrica.
	@Test
	void laMatrizEsSimetrica() {
		for (NivelRiesgo a : NivelRiesgo.values()) {
			for (NivelRiesgo b : NivelRiesgo.values()) {
				assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(a, b))
						.isEqualTo(ModeloRiesgoAuditoria.incorreccionMaterial(b, a));
			}
		}
	}

	@Test
	void sinAlgunComponenteNoHayIncorreccionMaterial() {
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(null, ALTO)).isNull();
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(ALTO, null)).isNull();
		assertThat(ModeloRiesgoAuditoria.incorreccionMaterial(null, null)).isNull();
	}

	// A mayor riesgo de que la incorrección exista, menos riesgo de no detectarla se puede aceptar.
	@Test
	void laDeteccionSugeridaEsElInverso() {
		assertThat(ModeloRiesgoAuditoria.deteccionSugerida(ALTO)).isEqualTo(BAJO);
		assertThat(ModeloRiesgoAuditoria.deteccionSugerida(MODERADO)).isEqualTo(MODERADO);
		assertThat(ModeloRiesgoAuditoria.deteccionSugerida(BAJO)).isEqualTo(ALTO);
		assertThat(ModeloRiesgoAuditoria.deteccionSugerida(null)).isNull();
	}
}
