-- estructura_propiedad era VARCHAR(60) mientras sus hermanas de la misma tabla (actividad_principal,
-- principales_clientes) ya eran TEXT — 60 caracteres no alcanzan para describir la estructura de
-- propiedad de una sociedad. Se iguala al tipo de sus hermanas.
ALTER TABLE naturaleza_entidad
    ALTER COLUMN estructura_propiedad TYPE TEXT;
