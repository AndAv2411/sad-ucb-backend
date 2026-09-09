-- porcentaje_seleccionado y porcentaje_desempeno viajan en fracción (0.015 = 1,5 %), como documenta
-- MaterialidadService, pero eran NUMERIC(5,2): con scale = 2 solo pueden representar porcentajes
-- enteros (0.015 se guardaba redondeado a 0.02 = 2 %). Se amplía a NUMERIC(5,4) para representar
-- fracciones con hasta cuatro decimales (0,01 % de resolución) sin truncar valores estándar de
-- auditoría como 1,5 % o 0,75 %. El contrato de la API no cambia: sigue siendo una fracción decimal.
--
-- Las filas ya guardadas quedan con el valor truncado por el bug — no hay forma de recuperar el
-- original a partir de lo persistido.
ALTER TABLE materialidad
    ALTER COLUMN porcentaje_seleccionado TYPE NUMERIC(5,4),
    ALTER COLUMN porcentaje_desempeno TYPE NUMERIC(5,4);
