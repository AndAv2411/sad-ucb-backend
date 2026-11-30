package bo.edu.ucb.saducb.shared.ia;

import bo.edu.ucb.saducb.common.exception.IaNoDisponibleException;

/**
 * Activo mientras sad-ucb.ia.url esté vacía: en desarrollo y en los tests, hasta que exista el servicio de
 * IA. Responde igual que si el servicio estuviera caído.
 */
class IaNoConfiguradaClient implements IaClient {

	@Override
	public int indexarDocumento(long documentoId, String nombreArchivo, String titulo, byte[] contenido, String tipoMime) {
		throw new IaNoDisponibleException();
	}

	@Override
	public void retirarDocumento(long documentoId) {
		throw new IaNoDisponibleException();
	}

	@Override
	public EstadoBaseIa estadoBase() {
		throw new IaNoDisponibleException();
	}

	@Override
	public String extraerTexto(String nombreArchivo, byte[] contenido, String tipoMime) {
		throw new IaNoDisponibleException();
	}

	@Override
	public RespuestaSugerenciasRiesgo sugerirRiesgos(SolicitudSugerenciasRiesgo solicitud) {
		throw new IaNoDisponibleException();
	}

	@Override
	public RespuestaSugerenciasProcedimiento sugerirProcedimientos(SolicitudSugerenciasProcedimiento solicitud) {
		throw new IaNoDisponibleException();
	}

	@Override
	public RespuestaSugerenciasAsuntoClave sugerirAsuntosClave(SolicitudSugerenciasAsuntoClave solicitud) {
		throw new IaNoDisponibleException();
	}

	@Override
	public RespuestaSugerenciasPreguntaControl sugerirPreguntasControl(SolicitudSugerenciasPreguntaControl solicitud) {
		throw new IaNoDisponibleException();
	}
}
