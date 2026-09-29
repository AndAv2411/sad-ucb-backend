package bo.edu.ucb.saducb.modules.diccionario.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Edición de una entrada del diccionario (2026-09-28). Reemplazo completo de los datos editables: lo que llega
 * en {@code null} queda vacío.
 *
 * <p>Qué <b>no</b> se edita, a propósito:
 * <ul>
 *   <li>La <b>categoría</b>: pasar de documento a video, o al revés, cambia de archivo a enlace. Eso es otra
 *       entrada, no una corrección de esta.
 *   <li>El <b>archivo</b>: si el documento está en la base de conocimientos de la IA, sus fragmentos describen
 *       el archivo actual, y cambiarlo los dejaría hablando de uno que ya no existe. Para subir otra versión se
 *       elimina la entrada y se agrega de nuevo.
 * </ul>
 *
 * @param nombre el título que ve el usuario
 * @param descripcion la <b>sección</b> que agrupa el listado (el nombre de la columna es histórico)
 * @param detalle la descripción de texto libre, para referencia
 * @param url el enlace, solo en los videos; en un documento tiene que llegar vacío
 */
public record DiccionarioDocumentoUpdateRequest(
		@NotBlank(message = "El nombre es obligatorio") @Size(max = 200, message = "Máximo 200 caracteres") String nombre,
		@Size(max = 80, message = "Máximo 80 caracteres") String descripcion,
		@Size(max = 5000, message = "Máximo 5000 caracteres") String detalle,
		@Size(max = 500, message = "Máximo 500 caracteres") String url) {
}
