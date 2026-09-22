package bo.edu.ucb.saducb.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Habilita las tareas programadas. Hoy hay una sola: la purga de
 * {@code token_revocado} ({@code PurgaTokensRevocados}).
 *
 * <p>Va en su propia clase y no colgada de otra configuración para que se vea que el proyecto tiene
 * un planificador corriendo. En un despliegue con más de una instancia, todas ejecutarían la tarea:
 * para la purga da igual —borrar dos veces lo mismo es inofensivo— pero conviene tenerlo presente
 * antes de agregar acá una tarea que no sea idempotente.
 */
@Configuration
@EnableScheduling
public class TareasProgramadasConfig {
}
