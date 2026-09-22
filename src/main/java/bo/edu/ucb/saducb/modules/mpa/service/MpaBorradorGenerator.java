package bo.edu.ucb.saducb.modules.mpa.service;

import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecurso;
import bo.edu.ucb.saducb.modules.alcance.entity.TipoEntregable;
import bo.edu.ucb.saducb.modules.alcance.service.ObjetivosEspecificos;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.service.ModeloRiesgoAuditoria;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.springframework.stereotype.Component;

/**
 * Construye el .docx del borrador del MPA en Java, sin plantilla subida con marcadores — no hay
 * ninguna plantilla real disponible (HANDOFF.md §13), y la estructura del documento se definió
 * analizando dos MPA reales que el usuario proporcionó.
 */
@Component
public class MpaBorradorGenerator {

	private static final String SIN_DATOS = "(pendiente — completar cuando se llene la fase correspondiente)";

	public byte[] generar(MpaBorradorDatos datos) {
		XWPFDocument doc = new XWPFDocument();
		try {
			encabezado(doc, datos);
			antecedentes(doc, datos);
			objetivosYAlcance(doc, datos);
			equipoDeTrabajo(doc, datos);
			presupuestoYRecursos(doc, datos);
			materialidad(doc, datos);
			valoracionDeRiesgo(doc, datos);
			controlInterno(doc, datos);
			origenYMetodologia(doc);
			normasAplicables(doc, datos);
			honorariosYFacturacion(doc);
			aprobacion(doc);

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.write(out);
			return out.toByteArray();
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo generar el borrador del MPA", ex);
		} finally {
			try {
				doc.close();
			} catch (IOException ignored) {
				// nada que hacer si falla el cierre de un documento que ya se escribió (o falló antes)
			}
		}
	}

	private void encabezado(XWPFDocument doc, MpaBorradorDatos datos) {
		titulo(doc, "MEMORANDO DE PLANIFICACIÓN DE AUDITORÍA");
		parrafo(doc, "Proyecto: " + datos.proyecto().getNombre());
		parrafo(doc, "Empresa auditada: " + datos.proyecto().getRazonSocial());
		parrafo(doc, "Período: " + datos.proyecto().getFechaInicio() + " – " + datos.proyecto().getFechaFin());
	}

	private void antecedentes(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "1. Antecedentes y conocimiento del negocio");
		EntornoExterno ee = datos.entornoExterno();
		parrafoOPlaceholder(doc, "Sector económico: " + textoO(ee, EntornoExterno::getSectorEconomico));
		// El texto completo de los dos marcos va en el numeral 10, que es la sección que el MPA tiene
		// para eso. Acá solo la remisión: el .docx se edita a mano en Word antes de entregarse, y dos
		// copias del mismo párrafo divergen a la primera corrección.
		parrafoOPlaceholder(doc, "Marco regulatorio y normativo: " + remisionMarcos(ee));
		parrafoOPlaceholder(doc, "Factores económicos actuales: " + textoO(ee, EntornoExterno::getFactoresEconomicosActuales));
		parrafoOPlaceholder(doc, "Objetivos, estrategias y riesgos del negocio: "
				+ textoO(ee, EntornoExterno::getObjetivosEstrategias));
		if (datos.competidores().isEmpty()) {
			placeholder(doc, "Competidores: " + SIN_DATOS);
		} else {
			parrafo(doc, "Competidores: " + String.join(", ", datos.competidores()));
		}

		NaturalezaEntidad ne = datos.naturalezaEntidad();
		parrafoOPlaceholder(doc, "Actividad principal: " + textoO(ne, NaturalezaEntidad::getActividadPrincipal));
		parrafoOPlaceholder(doc, "Estructura de propiedad: " + textoO(ne, NaturalezaEntidad::getEstructuraPropiedad));
		parrafoOPlaceholder(doc, "Principales clientes: " + textoO(ne, NaturalezaEntidad::getPrincipalesClientes));
	}

	private void objetivosYAlcance(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "2. Objetivos y alcance de la auditoría");
		AlcanceObjetivo ao = datos.alcanceObjetivo();
		parrafoOPlaceholder(doc, "Objetivo principal: " + textoO(ao, AlcanceObjetivo::getObjetivoPrincipal));
		objetivosEspecificos(doc, ObjetivosEspecificos.partir(textoO(ao, AlcanceObjetivo::getObjetivosEspecificos)));
		parrafoOPlaceholder(doc, "Alcance del trabajo: " + textoO(ao, AlcanceObjetivo::getAlcanceTrabajo));
	}

	// Uno por renglón y numerados (2026-09-22): antes era un párrafo, y una lista escrita a mano salía pegada.
	private void objetivosEspecificos(XWPFDocument doc, List<String> objetivos) {
		if (objetivos.isEmpty()) {
			placeholder(doc, "Objetivos específicos: (pendiente)");
			return;
		}
		parrafo(doc, "Objetivos específicos:");
		for (int i = 0; i < objetivos.size(); i++) {
			XWPFParagraph p = doc.createParagraph();
			p.setIndentationLeft(360);
			p.createRun().setText((i + 1) + ". " + objetivos.get(i));
		}
	}

	private void equipoDeTrabajo(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "3. Equipo de trabajo");
		List<EquipoEncargo> equipo = datos.equipo();
		if (equipo.isEmpty()) {
			placeholder(doc, SIN_DATOS);
		} else {
			XWPFTable tabla = doc.createTable(equipo.size() + 1, 3);
			encabezadosTabla(tabla, "Nombre", "Cargo", "Responsabilidad");
			for (int i = 0; i < equipo.size(); i++) {
				EquipoEncargo m = equipo.get(i);
				filaTabla(tabla, i + 1, m.getNombre(), textoOVacio(m.getCargo()), textoOVacio(m.getResponsabilidad()));
			}
		}
		placeholder(doc, "Verificar que el equipo listado siga vigente antes de enviar la versión final.");
	}

	private void presupuestoYRecursos(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "4. Presupuesto de tiempo y recursos");
		TiempoRecurso tr = datos.tiempoRecurso();
		if (tr == null) {
			placeholder(doc, SIN_DATOS);
		} else {
			parrafo(doc, "Presupuesto: " + textoOVacio(tr.getPresupuesto() == null ? null : tr.getPresupuesto().toString())
					+ " " + tr.getMoneda());
			parrafo(doc, "Fecha de inicio: " + textoOVacio(tr.getFechaInicio() == null ? null : tr.getFechaInicio().toString()));
			parrafo(doc, "Fecha de fin: " + textoOVacio(tr.getFechaFin() == null ? null : tr.getFechaFin().toString()));
			parrafo(doc,
					"Trabajo de campo: " + textoOVacio(tr.getFechaTrabajoCampoInicio() == null ? null : tr.getFechaTrabajoCampoInicio().toString())
							+ " – " + textoOVacio(tr.getFechaTrabajoCampoFin() == null ? null : tr.getFechaTrabajoCampoFin().toString()));
			parrafo(doc, "Reunión de cierre con gerencia: "
					+ textoOVacio(tr.getFechaReunionCierreGerencia() == null ? null : tr.getFechaReunionCierreGerencia().toString()));
		}
		if (datos.sucursales().isEmpty()) {
			placeholder(doc, "Sucursales: " + SIN_DATOS);
		} else {
			parrafo(doc, "Sucursales: " + String.join(", ", datos.sucursales()));
		}

		subtitulo(doc, "Informes a emitir");
		if (datos.entregables().isEmpty()) {
			placeholder(doc, SIN_DATOS);
		} else {
			for (TipoEntregable entregable : datos.entregables()) {
				parrafo(doc, "- " + entregable);
			}
		}
	}

	private void materialidad(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "5. Determinación de la importancia relativa");
		Materialidad m = datos.materialidad();
		if (m == null) {
			placeholder(doc, SIN_DATOS);
			return;
		}
		XWPFTable tabla = doc.createTable(6, 2);
		encabezadosTabla(tabla, "Detalle", "Valor");
		filaTabla(tabla, 1, "Valor base", textoOVacio(m.getValorBase()));
		filaTabla(tabla, 2, "Porcentaje seleccionado", textoOVacio(m.getPorcentajeSeleccionado()));
		filaTabla(tabla, 3, "Materialidad (criterio min–max)", textoOVacio(m.getMaterialidadCriterioMin()) + " – " + textoOVacio(m.getMaterialidadCriterioMax()));
		filaTabla(tabla, 4, "Materialidad global redondeada", textoOVacio(m.getValorRedondeado()));
		filaTabla(tabla, 5, "Materialidad de desempeño redondeada", textoOVacio(m.getValorDesempenoRedondeado()));
	}

	private void valoracionDeRiesgo(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "6. Valoración del riesgo");
		List<Riesgo> riesgos = datos.riesgos();
		if (riesgos.isEmpty()) {
			placeholder(doc, SIN_DATOS);
		} else {
			// El .docx se lee fuera del sistema, así que las siglas se explican antes de la tabla.
			parrafo(doc, "Modelo de riesgo de auditoría (NIA 200): RI = riesgo inherente, valorado por impacto y "
					+ "probabilidad; RC = riesgo de control; RIM = riesgo de incorrección material, combinación de "
					+ "ambos; RD = riesgo de detección aceptado. A mayor RIM, menor RD aceptable y mayor alcance de "
					+ "las pruebas sustantivas.");
			// Seis columnas y no ocho: POI reparte el ancho en partes iguales, y con una más la
			// descripción —lo único que alguien lee de corrido— queda en una tira de palabras cortadas.
			XWPFTable tabla = doc.createTable(riesgos.size() + 1, 6);
			encabezadosTabla(
					tabla, "Descripción", "Categoría", "Manejo", "Impacto x Probabilidad", "Puntuación", "RI / RC → RIM (RD)");
			for (int i = 0; i < riesgos.size(); i++) {
				Riesgo r = riesgos.get(i);
				filaTabla(tabla, i + 1,
						textoOVacio(r.getDescripcion()),
						textoOVacio(r.getCategoria()),
						r.getManejoRiesgo() == null ? "" : r.getManejoRiesgo().toString(),
						textoOVacio(r.getImpacto()) + " x " + textoOVacio(r.getProbabilidad()),
						textoOVacio(r.getPuntuacion()),
						modeloDeRiesgo(r));
			}
		}

		subtitulo(doc, "Anexo: Mapa de calor de riesgos");
		if (datos.mapasCalorAnexo().isEmpty()) {
			placeholder(doc, "No se subió una imagen del mapa de calor todavía. " + SIN_DATOS);
		} else {
			placeholder(doc, "Pegar aquí la imagen del mapa de calor exportada desde el sistema.");
			for (String nombreArchivo : datos.mapasCalorAnexo()) {
				placeholder(doc, "☐ " + nombreArchivo);
			}
		}
	}

	/** "Alto / Moderado → Alto (RD Bajo)", o "(pendiente)" mientras el riesgo no esté valorado del todo. */
	private String modeloDeRiesgo(Riesgo r) {
		NivelRiesgo inherente = ModeloRiesgoAuditoria.inherenteDe(r.getPuntuacion());
		NivelRiesgo incorreccion = ModeloRiesgoAuditoria.incorreccionMaterial(inherente, r.getRiesgoControl());
		if (incorreccion == null) {
			return "(pendiente)";
		}
		String deteccion = r.getRiesgoDeteccion() == null ? "sin definir" : etiqueta(r.getRiesgoDeteccion());
		return etiqueta(inherente) + " / " + etiqueta(r.getRiesgoControl()) + " → " + etiqueta(incorreccion)
				+ " (RD " + deteccion + ")";
	}

	private String etiqueta(NivelRiesgo nivel) {
		return switch (nivel) {
			case ALTO -> "Alto";
			case MODERADO -> "Moderado";
			case BAJO -> "Bajo";
		};
	}

	private void controlInterno(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "7. Análisis de control interno");
		parrafo(doc, "Se subieron " + datos.cantidadCuestionarios() + " cuestionario(s) de control interno — ver anexos en el sistema.");

		subtitulo(doc, "Anexo: Flujogramas de ciclos de negocio");
		if (datos.flujogramas().isEmpty()) {
			placeholder(doc, "No se subieron flujogramas todavía. " + SIN_DATOS);
		} else {
			placeholder(doc,
					"Pegar aquí la imagen de cada flujograma subido en formato PNG/JPEG. Los subidos en PDF o Word no se "
							+ "pueden pegar como imagen — adjuntarlos aparte al enviar la versión final.");
			for (MpaBorradorDatos.FlujogramaAnexo f : datos.flujogramas()) {
				placeholder(doc, "☐ " + f.nombreArchivo() + "  (ciclo: " + f.cicloNombre() + ")");
			}
		}
	}

	private void origenYMetodologia(XWPFDocument doc) {
		subtitulo(doc, "8. Origen de la auditoría");
		placeholder(doc, "[Completar]");
		subtitulo(doc, "9. Metodología y técnicas de auditoría");
		placeholder(doc, "[Completar]");
	}

	private void normasAplicables(XWPFDocument doc, MpaBorradorDatos datos) {
		subtitulo(doc, "10. Normas y disposiciones legales aplicables");
		EntornoExterno ee = datos.entornoExterno();
		// Las etiquetas explican la diferencia entre los dos marcos dentro del propio documento: el
		// .docx lo lee un docente fuera del sistema, sin los textos de ayuda del formulario a mano.
		// Mismo criterio que la leyenda de siglas de la sección 6.
		parrafoOPlaceholder(doc, "Marco regulatorio — leyes, entes reguladores y obligaciones sectoriales "
				+ "que rigen a la entidad: " + textoO(ee, EntornoExterno::getMarcoRegulatorio));
		parrafoOPlaceholder(doc, "Marco normativo — normas con las que se preparan los estados financieros "
				+ "y normas de auditoría aplicables: " + textoO(ee, EntornoExterno::getMarcoNormativo));
		placeholder(doc, "[Completar] con las demás disposiciones que apliquen al encargo.");
	}

	private void honorariosYFacturacion(XWPFDocument doc) {
		subtitulo(doc, "11. Honorarios y facturación");
		placeholder(doc, "[Completar]");
	}

	/**
	 * Remisión al numeral 10 cuando hay al menos un marco cargado. Con los dos vacíos devuelve "" para
	 * que la sección 1 marque el hueco como siempre, en vez de mandar al lector a una sección vacía.
	 */
	private String remisionMarcos(EntornoExterno ee) {
		boolean hayAlguno = !textoO(ee, EntornoExterno::getMarcoRegulatorio).isBlank()
				|| !textoO(ee, EntornoExterno::getMarcoNormativo).isBlank();
		return hayAlguno ? "ver el numeral 10." : "";
	}

	private void aprobacion(XWPFDocument doc) {
		subtitulo(doc, "Aprobación");
		parrafo(doc, "Elaborado por: ____________________________  Fecha: ______________");
		parrafo(doc, "Revisado por: ____________________________  Fecha: ______________");
		parrafo(doc, "Aprobado por: ____________________________  Fecha: ______________");
	}

	// --- helpers de formato ---

	private void titulo(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		XWPFRun r = p.createRun();
		r.setText(texto);
		r.setBold(true);
		r.setFontSize(16);
	}

	private void subtitulo(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingBefore(200);
		XWPFRun r = p.createRun();
		r.setText(texto);
		r.setBold(true);
		r.setFontSize(13);
	}

	private void parrafo(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		p.createRun().setText(texto);
	}

	private void placeholder(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		XWPFRun r = p.createRun();
		r.setText(texto);
		r.setItalic(true);
		r.setColor("808080");
	}

	private void parrafoOPlaceholder(XWPFDocument doc, String textoConEtiqueta) {
		if (textoConEtiqueta.endsWith(": ")) {
			placeholder(doc, textoConEtiqueta + "(pendiente)");
		} else {
			parrafo(doc, textoConEtiqueta);
		}
	}

	private <T> String textoO(T entidad, java.util.function.Function<T, String> extractor) {
		if (entidad == null) {
			return "";
		}
		String valor = extractor.apply(entidad);
		return valor == null ? "" : valor;
	}

	private String textoOVacio(Object valor) {
		return valor == null ? "(pendiente)" : valor.toString();
	}

	private void encabezadosTabla(XWPFTable tabla, String... encabezados) {
		for (int i = 0; i < encabezados.length; i++) {
			var cell = tabla.getRow(0).getCell(i);
			var run = cell.getParagraphs().get(0).createRun();
			run.setText(encabezados[i]);
			run.setBold(true);
		}
	}

	private void filaTabla(XWPFTable tabla, int fila, String... valores) {
		for (int i = 0; i < valores.length; i++) {
			tabla.getRow(fila).getCell(i).setText(valores[i]);
		}
	}
}
