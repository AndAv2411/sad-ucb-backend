package bo.edu.ucb.saducb.modules.seguridad.dto;

/**
 * La contraseña temporal recién generada, devuelta a quien la pidió.
 *
 * <p><b>Es el único DTO del proyecto que devuelve un secreto en claro</b>, y conviene que siga
 * siendo el único. No se guarda en claro en ningún lado: de la base solo sale el hash, y este valor
 * existe en la respuesta HTTP y en la pantalla del administrador que la pidió. Si se pierde antes de
 * entregarla, no hay forma de recuperarla — hay que generar otra, y la anterior deja de servir.
 *
 * <p>Por lo mismo, este valor no va a la bitácora (ver {@code UsuarioService.detalle}, que es una
 * lista blanca precisamente por esto), ni a los logs, ni a ninguna notificación.
 */
public record PasswordTemporalResponse(String password) {}
