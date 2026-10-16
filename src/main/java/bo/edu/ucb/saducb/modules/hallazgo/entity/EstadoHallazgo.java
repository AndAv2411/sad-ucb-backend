package bo.edu.ucb.saducb.modules.hallazgo.entity;

/**
 * La revisión de un hallazgo (V64, P5 de la presentación del 2026-10-13). Un rechazado queda como registro: no se edita
 * ni se borra, pero un revisor puede aceptarlo después. Editar uno aceptado lo vuelve a pendiente.
 */
public enum EstadoHallazgo {
	PENDIENTE,
	ACEPTADO,
	RECHAZADO
}
