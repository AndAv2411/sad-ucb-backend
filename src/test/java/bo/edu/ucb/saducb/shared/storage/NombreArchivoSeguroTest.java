package bo.edu.ucb.saducb.shared.storage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NombreArchivoSeguroTest {

	@Test
	void quedaSoloElUltimoSegmentoConCualquierBarra() {
		assertThat(NombreArchivoSeguro.limpiar("../../../../etc/passwd.pdf")).isEqualTo("passwd.pdf");
		assertThat(NombreArchivoSeguro.limpiar("..\\..\\Windows\\win.ini")).isEqualTo("win.ini");
		assertThat(NombreArchivoSeguro.limpiar("C:\\Users\\ana\\Escritorio\\balance.xlsx")).isEqualTo("balance.xlsx");
	}

	@Test
	void unNombreNormalNoCambia() {
		assertThat(NombreArchivoSeguro.limpiar("Población CxC 2025 (final).xlsx")).isEqualTo("Población CxC 2025 (final).xlsx");
	}

	@Test
	void puntosSolosVaciosONulosSonArchivo() {
		assertThat(NombreArchivoSeguro.limpiar("..")).isEqualTo("archivo");
		assertThat(NombreArchivoSeguro.limpiar("a/..")).isEqualTo("archivo");
		assertThat(NombreArchivoSeguro.limpiar("   ")).isEqualTo("archivo");
		assertThat(NombreArchivoSeguro.limpiar(null)).isEqualTo("archivo");
	}

	@Test
	void seQuitanLosCaracteresDeControl() {
		assertThat(NombreArchivoSeguro.limpiar("acta\u0000\n.pdf")).isEqualTo("acta.pdf");
	}

	@Test
	void unNombreLargoSeRecortaConservandoLaExtension() {
		String limpio = NombreArchivoSeguro.limpiar("x".repeat(400) + ".xlsx");
		assertThat(limpio).hasSize(NombreArchivoSeguro.MAXIMO).endsWith(".xlsx");
		// Una "extensión" absurdamente larga no se conserva: es parte del nombre.
		assertThat(NombreArchivoSeguro.limpiar("a." + "y".repeat(300))).hasSize(NombreArchivoSeguro.MAXIMO);
	}
}
