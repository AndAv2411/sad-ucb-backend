package bo.edu.ucb.saducb.common.exception;

import bo.edu.ucb.saducb.modules.sistema.service.RegistroSistemaService;
import bo.edu.ucb.saducb.modules.sistema.web.ReferenciaFiltro;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Set;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Traduce excepciones a ProblemDetail.
 *
 * Criterio para el texto de {@code detail} (2026-09-16): **no exponer cómo está armado el sistema**. Nada de mensajes
 * crudos de Spring en inglés (que nombran tipos de Java), rutas internas del storage ni valores recibidos devueltos
 * tal cual. Lo que sirve para diagnosticar va al log del servidor; al cliente le llega lo justo para corregir la
 * petición. Los nombres de parámetros sí se mencionan: son parte del contrato público de la API.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final RegistroSistemaService registroSistema;

	public GlobalExceptionHandler(RegistroSistemaService registroSistema) {
		this.registroSistema = registroSistema;
	}

	// El UNIQUE original sobre el texto exacto y el índice sobre lower(email) de V18.
	private static final Set<String> CONSTRAINTS_DE_EMAIL = Set.of("usuario_email_key", "usuario_email_lower_key", "uq_usuario_google_sub");

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ProblemDetail manejarValidacion(MethodArgumentNotValidException ex) {
		ProblemDetail problema = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problema.setTitle("Error de validación");
		problema.setType(URI.create("https://sad-ucb.ucb.edu.bo/errores/validacion"));
		problema.setDetail(ex.getBindingResult().getFieldErrors().stream()
				.map(error -> error.getField() + ": " + error.getDefaultMessage())
				.reduce((a, b) -> a + "; " + b)
				.orElse("Datos inválidos"));
		return problema;
	}

	@ExceptionHandler(CredencialesInvalidasException.class)
	public ProblemDetail manejarCredencialesInvalidas(CredencialesInvalidasException ex) {
		return problema(HttpStatus.UNAUTHORIZED, "Credenciales inválidas", ex.getMessage());
	}

	@ExceptionHandler(TokenInvalidoException.class)
	public ProblemDetail manejarTokenInvalido(TokenInvalidoException ex) {
		return problema(HttpStatus.UNAUTHORIZED, "Token inválido", ex.getMessage());
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ProblemDetail manejarAccesoDenegado(AccessDeniedException ex) {
		return problema(HttpStatus.FORBIDDEN, "Acceso denegado", "No tienes permisos para esta operación");
	}

	@ExceptionHandler(UsuarioNoEncontradoException.class)
	public ProblemDetail manejarUsuarioNoEncontrado(UsuarioNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Usuario no encontrado", ex.getMessage());
	}

	@ExceptionHandler(GoogleNoDisponibleException.class)
	public ProblemDetail manejarGoogleNoDisponible(GoogleNoDisponibleException ex) {
		return problema(HttpStatus.SERVICE_UNAVAILABLE, "Google no disponible", ex.getMessage());
	}

	@ExceptionHandler(CredencialGoogleInvalidaException.class)
	public ProblemDetail manejarCredencialGoogleInvalida(CredencialGoogleInvalidaException ex) {
		return problema(HttpStatus.UNAUTHORIZED, "Credencial de Google inválida", ex.getMessage());
	}

	// Lleva el correo y el nombre que dio Google: el frontend los usa para preguntar si crear la cuenta.
	@ExceptionHandler(CuentaGoogleNoRegistradaException.class)
	public ProblemDetail manejarCuentaGoogleNoRegistrada(CuentaGoogleNoRegistradaException ex) {
		ProblemDetail problema = problema(HttpStatus.NOT_FOUND, "Cuenta no registrada", ex.getMessage());
		problema.setProperty("email", ex.getEmail());
		problema.setProperty("nombre", ex.getNombre());
		return problema;
	}

	@ExceptionHandler(CuentaGoogleEnConflictoException.class)
	public ProblemDetail manejarCuentaGoogleEnConflicto(CuentaGoogleEnConflictoException ex) {
		return problema(HttpStatus.CONFLICT, "Cuenta existente", ex.getMessage());
	}

	@ExceptionHandler(DominioNoPermitidoException.class)
	public ProblemDetail manejarDominioNoPermitido(DominioNoPermitidoException ex) {
		return problema(HttpStatus.FORBIDDEN, "Dominio no permitido", ex.getMessage());
	}

	@ExceptionHandler(CuentaSinPasswordException.class)
	public ProblemDetail manejarCuentaSinPassword(CuentaSinPasswordException ex) {
		return problema(HttpStatus.CONFLICT, "Cuenta sin contraseña", ex.getMessage());
	}

	@ExceptionHandler(PasswordYaDefinidaException.class)
	public ProblemDetail manejarPasswordYaDefinida(PasswordYaDefinidaException ex) {
		return problema(HttpStatus.CONFLICT, "Contraseña ya definida", ex.getMessage());
	}

	@ExceptionHandler(CorreoNoAdmitidoException.class)
	public ProblemDetail manejarCorreoNoAdmitido(CorreoNoAdmitidoException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Correo no admitido", ex.getMessage());
	}

	@ExceptionHandler(RegistroSoloConGoogleException.class)
	public ProblemDetail manejarRegistroSoloConGoogle(RegistroSoloConGoogleException ex) {
		return problema(HttpStatus.FORBIDDEN, "Registro con Google", ex.getMessage());
	}

	@ExceptionHandler(EmailYaRegistradoException.class)
	public ProblemDetail manejarEmailDuplicado(EmailYaRegistradoException ex) {
		return problema(HttpStatus.CONFLICT, "Email duplicado", ex.getMessage());
	}

	// Dos registros simultáneos con el mismo email pasan los dos el existsByEmail de los servicios, y el segundo choca
	// con un índice único al insertar. Es el mismo conflicto que EmailYaRegistradoException y se responde igual;
	// cualquier otra violación de integridad sigue siendo un error inesperado.
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ProblemDetail manejarViolacionDeIntegridad(DataIntegrityViolationException ex, HttpServletRequest request) {
		String constraint = nombreDeConstraint(ex);
		if (constraint != null && CONSTRAINTS_DE_EMAIL.contains(constraint)) {
			return problema(HttpStatus.CONFLICT, "Email duplicado", "Ya existe un usuario registrado con ese email.");
		}
		// Dos /auth/refresh simultáneos con el mismo token pasan los dos la comprobación de «ya usado», y el segundo choca
		// con este UNIQUE al revocarlo (revisión del 2026-11-29, #8). Es un refresh repetido, no un error del servidor:
		// lo mismo que responde un refresh ya canjeado. El segundo nunca llegó a emitir tokens.
		if ("token_revocado_token_jti_key".equals(constraint)) {
			return problema(HttpStatus.UNAUTHORIZED, "Token inválido", "El refresh token ya fue utilizado o revocado");
		}
		return manejarErrorNoControlado(ex, request);
	}

	private static String nombreDeConstraint(Throwable ex) {
		for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
			if (causa instanceof ConstraintViolationException violacion) {
				return violacion.getConstraintName();
			}
		}
		return null;
	}

	@ExceptionHandler(ProyectoNoEncontradoException.class)
	public ProblemDetail manejarProyectoNoEncontrado(ProyectoNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Proyecto no encontrado", ex.getMessage());
	}

	@ExceptionHandler(MiembroYaExisteException.class)
	public ProblemDetail manejarMiembroYaExiste(MiembroYaExisteException ex) {
		return problema(HttpStatus.CONFLICT, "Miembro duplicado", ex.getMessage());
	}

	@ExceptionHandler(MiembroNoEncontradoException.class)
	public ProblemDetail manejarMiembroNoEncontrado(MiembroNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Miembro no encontrado", ex.getMessage());
	}

	@ExceptionHandler(FechasInvalidasException.class)
	public ProblemDetail manejarFechasInvalidas(FechasInvalidasException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Fechas inválidas", ex.getMessage());
	}

	@ExceptionHandler(FaseNoEncontradaException.class)
	public ProblemDetail manejarFaseNoEncontrada(FaseNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Fase no encontrada", ex.getMessage());
	}

	@ExceptionHandler(TransicionInvalidaException.class)
	public ProblemDetail manejarTransicionInvalida(TransicionInvalidaException ex) {
		return problema(HttpStatus.CONFLICT, "Transición inválida", ex.getMessage());
	}

	@ExceptionHandler(VersionEvidenciaException.class)
	public ProblemDetail manejarVersionEvidencia(VersionEvidenciaException ex) {
		return problema(HttpStatus.CONFLICT, "Versión no disponible", ex.getMessage());
	}

	@ExceptionHandler(MpaBloqueadoException.class)
	public ProblemDetail manejarMpaBloqueado(MpaBloqueadoException ex) {
		return problema(HttpStatus.CONFLICT, "MPA bloqueado", ex.getMessage());
	}

	@ExceptionHandler(NotificacionNoEncontradaException.class)
	public ProblemDetail manejarNotificacionNoEncontrada(NotificacionNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Notificación no encontrada", ex.getMessage());
	}

	@ExceptionHandler(OptimisticLockingFailureException.class)
	public ProblemDetail manejarBloqueoOptimista(OptimisticLockingFailureException ex) {
		return problema(
				HttpStatus.CONFLICT,
				"Conflicto de edición",
				"Otro usuario modificó este contenido mientras lo editabas. Vuelve a cargarlo e intenta de nuevo.");
	}

	@ExceptionHandler(EntregableDuplicadoException.class)
	public ProblemDetail manejarEntregableDuplicado(EntregableDuplicadoException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Entregable duplicado", ex.getMessage());
	}

	@ExceptionHandler(ArchivoNoEncontradoException.class)
	public ProblemDetail manejarArchivoNoEncontrado(ArchivoNoEncontradoException ex) {
		// Un registro que apunta a un archivo inexistente es una inconsistencia que conviene investigar: la ruta va al
		// log, no a la respuesta.
		log.warn("Archivo referenciado en la base pero ausente en el storage: {}", ex.getRutaObjeto());
		return problema(HttpStatus.NOT_FOUND, "Archivo no encontrado", ex.getMessage());
	}

	@ExceptionHandler(EvidenciaNoEncontradaException.class)
	public ProblemDetail manejarEvidenciaNoEncontrada(EvidenciaNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Evidencia no encontrada", ex.getMessage());
	}

	@ExceptionHandler(CampoInvalidoException.class)
	public ProblemDetail manejarCampoInvalido(CampoInvalidoException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Error de validación", ex.getMessage());
	}

	@ExceptionHandler(DescripcionDemasiadoLargaException.class)
	public ProblemDetail manejarDescripcionDemasiadoLarga(DescripcionDemasiadoLargaException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Error de validación", ex.getMessage());
	}

	@ExceptionHandler(ArchivoInvalidoException.class)
	public ProblemDetail manejarArchivoInvalido(ArchivoInvalidoException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Archivo inválido", ex.getMessage());
	}

	@ExceptionHandler(RiesgoNoEncontradoException.class)
	public ProblemDetail manejarRiesgoNoEncontrado(RiesgoNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Riesgo no encontrado", ex.getMessage());
	}

	@ExceptionHandler(NotaNoEncontradaException.class)
	public ProblemDetail manejarNotaNoEncontrada(NotaNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Nota no encontrada", ex.getMessage());
	}

	@ExceptionHandler(PreguntaNoEncontradaException.class)
	public ProblemDetail manejarPreguntaNoEncontrada(PreguntaNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Pregunta no encontrada", ex.getMessage());
	}

	@ExceptionHandler(SeccionNoEncontradaException.class)
	public ProblemDetail manejarSeccionNoEncontrada(SeccionNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Sección no encontrada", ex.getMessage());
	}

	@ExceptionHandler(FlujogramaDesactualizadoException.class)
	public ProblemDetail manejarFlujogramaDesactualizado(FlujogramaDesactualizadoException ex) {
		return problema(HttpStatus.CONFLICT, "Flujograma desactualizado", ex.getMessage());
	}

	@ExceptionHandler(OrdenDesactualizadoException.class)
	public ProblemDetail manejarOrdenDesactualizado(OrdenDesactualizadoException ex) {
		return problema(HttpStatus.CONFLICT, "Orden desactualizado", ex.getMessage());
	}

	@ExceptionHandler(CicloEnUsoException.class)
	public ProblemDetail manejarCicloEnUso(CicloEnUsoException ex) {
		return problema(HttpStatus.CONFLICT, "Ciclo en uso", ex.getMessage());
	}

	@ExceptionHandler(CicloConPreguntasException.class)
	public ProblemDetail manejarCicloConPreguntas(CicloConPreguntasException ex) {
		return problema(HttpStatus.CONFLICT, "Ciclo en uso", ex.getMessage());
	}

	@ExceptionHandler(FirmaBloqueadaException.class)
	public ProblemDetail manejarFirmaBloqueada(FirmaBloqueadaException ex) {
		return problema(HttpStatus.CONFLICT, "Firma bloqueada", ex.getMessage());
	}

	@ExceptionHandler(DiccionarioDocumentoNoEncontradoException.class)
	public ProblemDetail manejarDiccionarioDocumentoNoEncontrado(DiccionarioDocumentoNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Documento no encontrado", ex.getMessage());
	}

	/**
	 * Una falla de la IA queda en «Estado del sistema» (V66) con su causa técnica, salvo que la IA esté apagada por
	 * configuración (sin causa): eso no es una falla, y cada clic en un botón de IA llenaría el registro. Tampoco una
	 * consulta de estado (GET: el de la base de la IA en el diccionario), como el /health: con la IA caída, cada visita
	 * al diccionario la repetiría, y «Estado del sistema» ya la muestra «Sin respuesta».
	 */
	@ExceptionHandler(IaNoDisponibleException.class)
	public ProblemDetail manejarIaNoDisponible(IaNoDisponibleException ex, HttpServletRequest request) {
		ProblemDetail problema = problema(HttpStatus.SERVICE_UNAVAILABLE, "Servicio de IA no disponible", ex.getMessage());
		if (ex.causaTecnica() != null && !HttpMethod.GET.matches(request.getMethod())) {
			registroSistema.registrarFallaIa(ex.causaTecnica(), request.getMethod(), request.getRequestURI());
			conReferencia(problema);
		}
		return problema;
	}

	@ExceptionHandler(AsuntoClaveNoEncontradoException.class)
	public ProblemDetail manejarAsuntoClaveNoEncontrado(AsuntoClaveNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Asunto clave no encontrado", ex.getMessage());
	}

	@ExceptionHandler(ProcedimientoNoEncontradoException.class)
	public ProblemDetail manejarProcedimientoNoEncontrado(ProcedimientoNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Procedimiento no encontrado", ex.getMessage());
	}

	@ExceptionHandler(SinRiesgosEvaluadosException.class)
	public ProblemDetail manejarSinRiesgosEvaluados(SinRiesgosEvaluadosException ex) {
		return problema(HttpStatus.CONFLICT, "Sin riesgos evaluados", ex.getMessage());
	}

	@ExceptionHandler(PreguntaBancoNoEncontradaException.class)
	public ProblemDetail manejarPreguntaBancoNoEncontrada(PreguntaBancoNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Pregunta no encontrada", ex.getMessage());
	}

	@ExceptionHandler(SinDatosParaAsuntosClaveException.class)
	public ProblemDetail manejarSinDatosParaAsuntosClave(SinDatosParaAsuntosClaveException ex) {
		return problema(HttpStatus.CONFLICT, "Sin datos del proyecto", ex.getMessage());
	}

	@ExceptionHandler(SinDatosParaPreguntasControlException.class)
	public ProblemDetail manejarSinDatosParaPreguntasControl(SinDatosParaPreguntasControlException ex) {
		return problema(HttpStatus.CONFLICT, "Sin datos del proyecto", ex.getMessage());
	}

	@ExceptionHandler(IaOcupadaException.class)
	public ProblemDetail manejarIaOcupada(IaOcupadaException ex) {
		return problema(HttpStatus.CONFLICT, "IA ocupada", ex.getMessage());
	}

	@ExceptionHandler(LimiteConsultasIaException.class)
	public ProblemDetail manejarLimiteConsultasIa(LimiteConsultasIaException ex) {
		return problema(HttpStatus.CONFLICT, "Límite de consultas de IA", ex.getMessage());
	}

	@ExceptionHandler(ConsultaIaEnCursoException.class)
	public ProblemDetail manejarConsultaIaEnCurso(ConsultaIaEnCursoException ex) {
		return problema(HttpStatus.CONFLICT, "Consulta en curso", ex.getMessage());
	}

	@ExceptionHandler(BaseConocimientoVaciaException.class)
	public ProblemDetail manejarBaseConocimientoVacia(BaseConocimientoVaciaException ex) {
		return problema(HttpStatus.CONFLICT, "Base de conocimientos vacía", ex.getMessage());
	}

	@ExceptionHandler(DocumentoNoProcesableException.class)
	public ProblemDetail manejarDocumentoNoProcesable(DocumentoNoProcesableException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Documento no procesable", ex.getMessage());
	}

	@ExceptionHandler(HallazgoRechazadoException.class)
	public ProblemDetail manejarHallazgoRechazado(HallazgoRechazadoException ex) {
		return problema(HttpStatus.CONFLICT, "Hallazgo rechazado", ex.getMessage());
	}

	@ExceptionHandler(HallazgoNoEncontradoException.class)
	public ProblemDetail manejarHallazgoNoEncontrado(HallazgoNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Hallazgo no encontrado", ex.getMessage());
	}

	@ExceptionHandler(MuestreoNoEncontradoException.class)
	public ProblemDetail manejarMuestreoNoEncontrado(MuestreoNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Muestreo no encontrado", ex.getMessage());
	}

	@ExceptionHandler(SinSorteoException.class)
	public ProblemDetail manejarSinSorteo(SinSorteoException ex) {
		return problema(HttpStatus.CONFLICT, "Sin sorteo", ex.getMessage());
	}

	@ExceptionHandler(MuestreoConfiguracionInvalidaException.class)
	public ProblemDetail manejarMuestreoConfiguracionInvalida(MuestreoConfiguracionInvalidaException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Configuración de muestreo inválida", ex.getMessage());
	}

	@ExceptionHandler(CicloAuditoriaNoEncontradoException.class)
	public ProblemDetail manejarCicloAuditoriaNoEncontrado(CicloAuditoriaNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Ciclo de auditoría no encontrado", ex.getMessage());
	}

	@ExceptionHandler(CicloAuditoriaYaExisteException.class)
	public ProblemDetail manejarCicloAuditoriaYaExiste(CicloAuditoriaYaExisteException ex) {
		return problema(HttpStatus.CONFLICT, "Ciclo de auditoría duplicado", ex.getMessage());
	}

	// Estas tres son excepciones estándar de Spring MVC que, sin este handler, caen en el catch-all
	// genérico de más abajo y responden 500 — porque esta clase no extiende ResponseEntityExceptionHandler,
	// así que Spring no les da su status por defecto (415/400) automáticamente. Encontradas en
	// POST /diccionario (multipart sin Content-Type correcto, sin campos, o con categoria inválida),
	// pero son de aplicación general a cualquier endpoint con @RequestParam.
	// Antes se devolvía ex.getMessage() tal cual: "Content-Type 'application/json' is not supported".
	@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
	public ProblemDetail manejarMediaTypeNoSoportado(HttpMediaTypeNotSupportedException ex) {
		return problema(
				HttpStatus.BAD_REQUEST,
				"Tipo de contenido no soportado",
				"El formato de la petición no es el que espera esta operación.");
	}

	// Antes: "Required request parameter 'nombre' for method parameter type String is not present" — en inglés y
	// nombrando el tipo de Java del parámetro.
	@ExceptionHandler(MissingServletRequestParameterException.class)
	public ProblemDetail manejarParametroFaltante(MissingServletRequestParameterException ex) {
		return problema(
				HttpStatus.BAD_REQUEST,
				"Falta un parámetro requerido",
				"Falta el parámetro '" + ex.getParameterName() + "'.");
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ProblemDetail manejarTipoDeParametroInvalido(MethodArgumentTypeMismatchException ex) {
		return problema(
				HttpStatus.BAD_REQUEST,
				"Parámetro inválido",
				// Sin devolver el valor recibido: repetir en la respuesta lo que mandó el cliente no le aporta nada y es
				// una mala costumbre con entradas que nadie validó.
				"El parámetro '" + ex.getName() + "' tiene un valor inválido.");
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ProblemDetail manejarArchivoDemasiadoGrande(MaxUploadSizeExceededException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Archivo inválido", "El archivo supera el tamaño máximo permitido");
	}

	// Tres casos más de la misma familia que los de arriba, encontrados el 2026-09-11 a partir de DELETE /usuarios/:
	// sin estos handlers también caían en el catch-all y respondían 500.
	//
	// Ruta inexistente. Desde Spring 6 la barra final ya no equivale a la ruta sin ella (/usuarios/ no es /usuarios),
	// y una ruta que no coincide con ningún endpoint se busca como recurso estático.
	@ExceptionHandler(NoResourceFoundException.class)
	public ProblemDetail manejarRutaInexistente(NoResourceFoundException ex) {
		return problema(HttpStatus.NOT_FOUND, "Ruta inexistente", "La ruta solicitada no existe.");
	}

	// La ruta existe, pero no admite ese método. Va con el encabezado Allow, que la especificación de HTTP exige en un
	// 405 y que la excepción ya trae armado.
	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ProblemDetail> manejarMetodoNoPermitido(HttpRequestMethodNotSupportedException ex) {
		ProblemDetail problema = problema(
				HttpStatus.METHOD_NOT_ALLOWED,
				"Método no permitido",
				"Esta operación no admite el método utilizado.");
		return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(ex.getHeaders()).body(problema);
	}

	// Cuerpo que no es JSON válido, o con un valor que no se puede convertir (una fecha o un enum mal escritos).
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ProblemDetail manejarCuerpoIlegible(HttpMessageNotReadableException ex) {
		return problema(
				HttpStatus.BAD_REQUEST,
				"Cuerpo inválido",
				"El cuerpo de la petición no es un JSON válido o tiene un valor con un formato incorrecto.");
	}

	@ExceptionHandler(UsuarioNoEncontradoPorEmailException.class)
	public ProblemDetail manejarUsuarioNoEncontradoPorEmail(UsuarioNoEncontradoPorEmailException ex) {
		return problema(HttpStatus.NOT_FOUND, "Usuario no encontrado", ex.getMessage());
	}

	@ExceptionHandler(InvitacionNoEncontradaException.class)
	public ProblemDetail manejarInvitacionNoEncontrada(InvitacionNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Invitación no encontrada", ex.getMessage());
	}

	@ExceptionHandler(InvitacionYaExisteException.class)
	public ProblemDetail manejarInvitacionYaExiste(InvitacionYaExisteException ex) {
		return problema(HttpStatus.CONFLICT, "Invitación duplicada", ex.getMessage());
	}

	@ExceptionHandler(InvitacionYaRespondidaException.class)
	public ProblemDetail manejarInvitacionYaRespondida(InvitacionYaRespondidaException ex) {
		return problema(HttpStatus.CONFLICT, "Invitación ya respondida", ex.getMessage());
	}

	@ExceptionHandler(UltimoMiembroException.class)
	public ProblemDetail manejarUltimoMiembro(UltimoMiembroException ex) {
		return problema(HttpStatus.CONFLICT, "Último miembro", ex.getMessage());
	}

	@ExceptionHandler(BalanceMinimoRolException.class)
	public ProblemDetail manejarBalanceMinimoRol(BalanceMinimoRolException ex) {
		return problema(HttpStatus.CONFLICT, "Balance de roles", ex.getMessage());
	}

	@ExceptionHandler(SoloDireccionException.class)
	public ProblemDetail manejarSoloDireccion(SoloDireccionException ex) {
		return problema(HttpStatus.FORBIDDEN, ex.getTitulo(), ex.getMessage());
	}

	@ExceptionHandler(CambioRolPropioException.class)
	public ProblemDetail manejarCambioRolPropio(CambioRolPropioException ex) {
		return problema(HttpStatus.CONFLICT, "Cambio de rol propio", ex.getMessage());
	}

	@ExceptionHandler(AutoBloqueoAdministradorException.class)
	public ProblemDetail manejarAutoBloqueoAdministrador(AutoBloqueoAdministradorException ex) {
		return problema(HttpStatus.CONFLICT, "Auto-bloqueo", ex.getMessage());
	}

	@ExceptionHandler(ProyectoConFasesAprobadasException.class)
	public ProblemDetail manejarProyectoConFasesAprobadas(ProyectoConFasesAprobadasException ex) {
		return problema(HttpStatus.CONFLICT, "Proyecto con fases aprobadas", ex.getMessage());
	}

	@ExceptionHandler(ContrasenaActualIncorrectaException.class)
	public ProblemDetail manejarContrasenaActualIncorrecta(ContrasenaActualIncorrectaException ex) {
		return problema(HttpStatus.UNAUTHORIZED, "Contraseña incorrecta", ex.getMessage());
	}

	@ExceptionHandler(ContrasenaSinCambiosException.class)
	public ProblemDetail manejarContrasenaSinCambios(ContrasenaSinCambiosException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Sin cambios", ex.getMessage());
	}

	// Red de seguridad final: cualquier excepción no controlada explícitamente arriba (una
	// DataIntegrityViolationException por una FK que se nos escapó, un IllegalArgumentException de
	// una librería de terceros, un NullPointerException) termina acá en vez de dejar que el manejador
	// de errores por defecto de Spring exponga el mensaje/stacktrace de la excepción real al cliente.
	// El detalle completo va al log del servidor; el cliente solo recibe un 500 genérico.
	// Dos más de la familia de los 4xx que caían acá (2026-10-16, al empezar a registrar los 500): un multipart sin la
	// parte que se espera, y un Accept que la operación no puede dar.
	@ExceptionHandler(MissingServletRequestPartException.class)
	public ProblemDetail manejarParteFaltante(MissingServletRequestPartException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Falta un parámetro requerido", "Falta la parte '" + ex.getRequestPartName() + "'.");
	}

	@ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
	public ProblemDetail manejarFormatoNoAceptable(HttpMediaTypeNotAcceptableException ex) {
		return problema(HttpStatus.NOT_ACCEPTABLE, "Formato no disponible", "Esta operación no puede responder en el formato pedido.");
	}

	/**
	 * Lo que no se esperaba: 500, y queda en «Estado del sistema» (V66) con la referencia de la petición, que también va
	 * en la respuesta para que el usuario la pueda dar. Si el cliente cortó la conexión (cerró la pestaña a mitad de una
	 * descarga) no es una falla: no se registra.
	 */
	@ExceptionHandler(Exception.class)
	public ProblemDetail manejarErrorNoControlado(Exception ex, HttpServletRequest request) {
		if (esConexionCortadaPorElCliente(ex)) {
			log.debug("El cliente cortó la conexión: {}", ex.getMessage());
		} else {
			log.error("Error no controlado", ex);
			registroSistema.registrarErrorBackend(ex, request.getMethod(), request.getRequestURI(), 500);
		}
		return conReferencia(problema(
				HttpStatus.INTERNAL_SERVER_ERROR,
				"Error interno",
				"Ocurrió un error inesperado. Si el problema persiste, contacta al equipo responsable del sistema."));
	}

	/** La referencia de la petición (V66), para que el usuario la dé y IT la encuentre en «Estado del sistema». */
	private static ProblemDetail conReferencia(ProblemDetail problema) {
		String referencia = ReferenciaFiltro.actual();
		if (referencia != null) {
			problema.setProperty("referencia", referencia);
		}
		return problema;
	}

	private static boolean esConexionCortadaPorElCliente(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
			if (t instanceof AsyncRequestNotUsableException || t.getClass().getSimpleName().equals("ClientAbortException")) {
				return true;
			}
		}
		return false;
	}

	private ProblemDetail problema(HttpStatus status, String titulo, String detalle) {
		ProblemDetail problema = ProblemDetail.forStatus(status);
		problema.setTitle(titulo);
		problema.setDetail(detalle);
		return problema;
	}
}
