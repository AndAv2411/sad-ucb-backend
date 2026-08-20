package bo.edu.ucb.saducb.modules.proyecto.entity;

public enum RolProyecto {
	GERENTE,
	SUPERVISOR,
	SENIOR,
	JUNIOR;

	public boolean esRevisor() {
		return this == GERENTE || this == SUPERVISOR;
	}

	public boolean esOperativo() {
		return this == SENIOR || this == JUNIOR;
	}
}
