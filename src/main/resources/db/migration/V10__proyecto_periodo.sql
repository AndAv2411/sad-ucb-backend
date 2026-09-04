-- Período académico del proyecto (ej. "2026-1", "2026-2") — agrupa los proyectos por cohorte de
-- estudiantes/semestre. Nullable: los proyectos que ya existen no pertenecen a ninguna cohorte y no
-- tiene sentido inventarles una; de acá en adelante ProyectoCreateRequest lo exige (@NotBlank), así
-- que todo proyecto nuevo lo tiene.
--
-- Formato fijo "YYYY-N" (N ∈ {1,2}) en vez de texto libre: es lo que hace que el filtro sirva para
-- agrupar de verdad — con texto libre conviven "2026-1", "2026-I", "1/2026" y "Semestre 1" como si
-- fueran períodos distintos. De paso, ese formato ordena bien alfabéticamente, sin lógica extra.
-- Validado en dos sitios: este CHECK (defensa real contra cualquier vía de escritura, no solo la API)
-- y @Pattern en el DTO (mensaje de error legible antes de llegar a la base).
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE proyecto ADD COLUMN periodo VARCHAR(10);
ALTER TABLE proyecto ADD CONSTRAINT chk_proyecto_periodo CHECK (periodo IS NULL OR periodo ~ '^\d{4}-[12]$');
