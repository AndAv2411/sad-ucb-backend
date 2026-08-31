package bo.edu.ucb.saducb.modules.diccionario.dto;

import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import java.time.OffsetDateTime;

public record DiccionarioDocumentoResponse(
		Long id,
		CategoriaDiccionario categoria,
		String nombre,
		String descripcion,
		String url,
		Long subidoPor,
		OffsetDateTime subidoEn) {

	/** Para VIDEO, url es el enlace externo tal cual se guardó; para DOCUMENTO, el endpoint de descarga. */
	public static DiccionarioDocumentoResponse desde(DiccionarioDocumento d) {
		String url = d.getCategoria() == CategoriaDiccionario.VIDEO
				? d.getUrlStorage()
				: "/api/v1/diccionario/" + d.getId() + "/download";
		return new DiccionarioDocumentoResponse(
				d.getId(), d.getCategoria(), d.getNombre(), d.getDescripcion(), url, d.getSubidoPor(), d.getSubidoEn());
	}
}
