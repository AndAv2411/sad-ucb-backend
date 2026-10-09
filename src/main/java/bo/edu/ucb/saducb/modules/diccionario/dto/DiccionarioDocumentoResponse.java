package bo.edu.ucb.saducb.modules.diccionario.dto;

import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * admiteIa: si el documento se puede incorporar a la base de conocimiento de la IA (PDF o Word .docx).
 * estadoIa: null si no forma parte de esa base. fragmentosIa: cuántos fragmentos tiene en ella.
 * usosIa (V60): en qué sugerencias de la IA se consulta, códigos de UsoIa; vacía = en todas.
 */
public record DiccionarioDocumentoResponse(
		Long id,
		CategoriaDiccionario categoria,
		String nombre,
		String descripcion,
		String detalle,
		String url,
		Long subidoPor,
		OffsetDateTime subidoEn,
		boolean admiteIa,
		EstadoIndexacionIa estadoIa,
		Integer fragmentosIa,
		List<String> usosIa) {

	/** Para VIDEO, url es el enlace externo tal cual se guardó; para DOCUMENTO, el endpoint de descarga. */
	public static DiccionarioDocumentoResponse desde(DiccionarioDocumento d) {
		String url = d.getCategoria() == CategoriaDiccionario.VIDEO
				? d.getUrlStorage()
				: "/api/v1/diccionario/" + d.getId() + "/download";
		return new DiccionarioDocumentoResponse(
				d.getId(),
				d.getCategoria(),
				d.getNombre(),
				d.getDescripcion(),
				d.getDetalle(),
				url,
				d.getSubidoPor(),
				d.getSubidoEn(),
				d.admiteIa(),
				d.getEstadoIa(),
				d.getFragmentosIa(),
				d.getUsosIa() == null ? List.of() : List.copyOf(d.getUsosIa()));
	}
}
