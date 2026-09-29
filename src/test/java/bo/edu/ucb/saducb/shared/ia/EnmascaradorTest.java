package bo.edu.ucb.saducb.shared.ia;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** El enmascarado reversible, sin Spring: qué se reemplaza, qué no, y que la vuelta devuelve lo mismo. */
class EnmascaradorTest {

	@Test
	void reemplazaSinDistinguirMayusculasYRestituyeElValorOriginal() {
		Enmascarador e = new Enmascarador();
		assertThat(e.registrar("Rosario Quispe", "PERSONA")).isEqualTo("PERSONA_01");
		String enmascarado = e.enmascarar("Firmado por ROSARIO QUISPE, contadora.");
		assertThat(enmascarado).isEqualTo("Firmado por PERSONA_01, contadora.");
		assertThat(e.restituir(enmascarado)).isEqualTo("Firmado por Rosario Quispe, contadora.");
	}

	// "Embotelladora Andina S.A." aparece escrita de las dos formas en los textos del estudiante.
	@Test
	void laRazonSocialSeReconoceConYSinSufijoSocietario() {
		Enmascarador e = new Enmascarador();
		e.registrarRazonSocial("Embotelladora Andina S.A.", "ENTIDAD");
		assertThat(e.enmascarar("Embotelladora Andina S.A. y embotelladora  andina"))
				.isEqualTo("ENTIDAD_01 y ENTIDAD_01");
		assertThat(e.restituir("ENTIDAD_01")).isEqualTo("Embotelladora Andina S.A.");
	}

	@Test
	void noReemplazaDentroDeOtraPalabra() {
		Enmascarador e = new Enmascarador();
		e.registrar("Ande", "ENTIDAD");
		assertThat(e.enmascarar("Andes, Ande y ande.")).isEqualTo("Andes, ENTIDAD_01 y ENTIDAD_01.");
	}

	@Test
	void funcionaConTildesYEnes() {
		Enmascarador e = new Enmascarador();
		e.registrar("Ñandú Díaz", "PERSONA");
		assertThat(e.enmascarar("Según ÑANDÚ DÍAZ.")).isEqualTo("Según PERSONA_01.");
	}

	// El más largo gana: si no, "Andina" se comería el principio de "Andina Bebidas" y quedaría " Bebidas" suelto.
	@Test
	void elValorMasLargoGana() {
		Enmascarador e = new Enmascarador();
		e.registrar("Andina", "COMPETIDOR");
		e.registrar("Andina Bebidas", "ENTIDAD");
		assertThat(e.enmascarar("Andina Bebidas compite con Andina")).isEqualTo("ENTIDAD_01 compite con COMPETIDOR_01");
	}

	@Test
	void elMismoValorTieneSiempreElMismoMarcadorYCadaPrefijoCuentaAparte() {
		Enmascarador e = new Enmascarador();
		assertThat(e.registrar("Ana Pérez", "PERSONA")).isEqualTo("PERSONA_01");
		assertThat(e.registrar("ANA PÉREZ", "PERSONA")).isEqualTo("PERSONA_01");
		assertThat(e.registrar("Luis Rojas", "PERSONA")).isEqualTo("PERSONA_02");
		assertThat(e.registrar("Pil Andina", "COMPETIDOR")).isEqualTo("COMPETIDOR_01");
	}

	// Enmascarar "SA" o "Luz" en todo el texto rompería palabras comunes; se prefiere no registrarlos.
	@Test
	void unValorDemasiadoCortoOVacioNoSeRegistra() {
		Enmascarador e = new Enmascarador();
		assertThat(e.registrar("Luz", "PERSONA")).isNull();
		assertThat(e.registrar("   ", "PERSONA")).isNull();
		assertThat(e.registrar(null, "PERSONA")).isNull();
		assertThat(e.enmascarar("Luz del día")).isEqualTo("Luz del día");
	}

	// Un marcador que la IA inventó (no se le dio) no se "restituye" a nada: queda como vino.
	@Test
	void unMarcadorDesconocidoQuedaComoVino() {
		Enmascarador e = new Enmascarador();
		e.registrar("Rosario Quispe", "PERSONA");
		assertThat(e.restituir("PERSONA_01 y PERSONA_07")).isEqualTo("Rosario Quispe y PERSONA_07");
	}

	@Test
	void unValorConCaracteresEspecialesNoRompeLaExpresion() {
		Enmascarador e = new Enmascarador();
		e.registrarRazonSocial("Import (Bolivia) S.R.L.", "ENTIDAD");
		assertThat(e.enmascarar("Cliente: Import (Bolivia) S.R.L.")).isEqualTo("Cliente: ENTIDAD_01");
		assertThat(e.enmascarar(null)).isNull();
	}
}
