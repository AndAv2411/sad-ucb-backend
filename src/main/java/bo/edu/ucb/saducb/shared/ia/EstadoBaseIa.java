package bo.edu.ucb.saducb.shared.ia;

/**
 * Lo que hay en la base de conocimientos de la IA, según el propio servicio (2026-10-08): es el que la usa, así que
 * es la cuenta que vale. {@code desactualizados}: fragmentos de otro modelo de embeddings, que la búsqueda ignora
 * hasta que se reindexen.
 */
public record EstadoBaseIa(int documentos, int fragmentos, int desactualizados, String modeloEmbeddings) {
}
