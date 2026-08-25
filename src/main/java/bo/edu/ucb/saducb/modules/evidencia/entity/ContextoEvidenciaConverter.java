package bo.edu.ucb.saducb.modules.evidencia.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * El CHECK de evidencia.contexto en el esquema usa valores en minúscula
 * ('cuestionario_ci', 'analisis_riesgo', ...) — inconsistente con el resto de las tablas, que usan
 * mayúscula. Se respeta el esquema tal cual (fuente de verdad) sin forzar nombres de enum en
 * minúscula, que rompería la convención del resto del código.
 */
@Converter(autoApply = true)
public class ContextoEvidenciaConverter implements AttributeConverter<ContextoEvidencia, String> {

	@Override
	public String convertToDatabaseColumn(ContextoEvidencia attribute) {
		return attribute == null ? null : attribute.name().toLowerCase();
	}

	@Override
	public ContextoEvidencia convertToEntityAttribute(String dbData) {
		return dbData == null ? null : ContextoEvidencia.valueOf(dbData.toUpperCase());
	}
}
