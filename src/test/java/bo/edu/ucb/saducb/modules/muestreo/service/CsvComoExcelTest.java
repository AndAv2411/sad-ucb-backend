package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** El CSV de población convertido a Excel (2026-10-01). Sin Spring: funciones puras. */
class CsvComoExcelTest {

	@Test
	void detectaElSeparadorQueAparecePareoEnTodasLasLineas() {
		assertThat(CsvComoExcel.detectarSeparador("a;b;c\n1;2,5;3\n")).isEqualTo(';');
		assertThat(CsvComoExcel.detectarSeparador("a,b,c\n1,2,3\n")).isEqualTo(',');
		assertThat(CsvComoExcel.detectarSeparador("a\tb\n1\t2\n")).isEqualTo('\t');
		// Una sola columna: no hay separador, y se lee igual.
		assertThat(CsvComoExcel.detectarSeparador("Cliente\nAna\n")).isEqualTo(';');
	}

	// Un CSV de Excel en español viene en Windows-1252: sin detectarlo, «Peñaranda» llegaba roto.
	@Test
	void leeUtf8ConYSinBomYWindows1252() {
		assertThat(CsvComoExcel.decodificar("Peñaranda".getBytes(StandardCharsets.UTF_8))).isEqualTo("Peñaranda");
		byte[] conBom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'A', 'n', 'a'};
		assertThat(CsvComoExcel.decodificar(conBom)).isEqualTo("Ana");
		assertThat(CsvComoExcel.decodificar("Peñaranda".getBytes(Charset.forName("windows-1252")))).isEqualTo("Peñaranda");
	}

	@Test
	void respetaLasComillasComoRfc4180() {
		List<List<String>> filas = CsvComoExcel.leer("a;\"b;c\";\"dice \"\"hola\"\"\"\r\n1;\"dos\nlíneas\";3", ';');
		assertThat(filas.get(0)).containsExactly("a", "b;c", "dice \"hola\"");
		assertThat(filas.get(1)).containsExactly("1", "dos\nlíneas", "3");
	}

	// Lo que es claramente un número se convierte, para poder sumarlo; un código queda como texto.
	@Test
	void convierteMontosYCantidadesPeroNoCodigos() {
		assertThat(CsvComoExcel.comoNumero("1.234,50")).isEqualByComparingTo(new BigDecimal("1234.50"));
		assertThat(CsvComoExcel.comoNumero("US$ 1,234.50")).isEqualByComparingTo(new BigDecimal("1234.50"));
		assertThat(CsvComoExcel.comoNumero("(500)")).isEqualByComparingTo(new BigDecimal("-500"));
		assertThat(CsvComoExcel.comoNumero("12")).isEqualByComparingTo(new BigDecimal("12"));
		assertThat(CsvComoExcel.comoNumero("0,75")).isEqualByComparingTo(new BigDecimal("0.75"));
		assertThat(CsvComoExcel.comoNumero("00123")).isNull();
		assertThat(CsvComoExcel.comoNumero("1.1.01")).isNull();
		assertThat(CsvComoExcel.comoNumero("1234567890123456")).isNull();
		assertThat(CsvComoExcel.comoNumero("CXC-1001")).isNull();
		assertThat(CsvComoExcel.comoNumero("31/12/2025")).isNull();
	}

	@Test
	void unBinarioNoPareceTexto() {
		assertThat(CsvComoExcel.pareceTexto(new byte[] {'a', 0, 'b'})).isFalse();
		assertThat(CsvComoExcel.pareceTexto("a;b\n".getBytes(StandardCharsets.UTF_8))).isTrue();
	}
}
