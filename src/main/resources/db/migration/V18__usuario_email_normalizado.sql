-- Emails sin distinción de mayúsculas (2026-09-16). Hasta acá el UNIQUE de usuario.email comparaba el texto
-- exacto: «ana@ucb.edu.bo» y «Ana@ucb.edu.bo» podían ser dos cuentas, y el login y las invitaciones fallaban si
-- se escribía el correo con otra capitalización. La aplicación ahora normaliza todo email que recibe (sin espacios
-- alrededor y en minúsculas, ver common/Emails.java); esta migración deja los existentes en esa forma y agrega
-- un índice único sobre lower(email) para que la base tampoco admita variantes.
--
-- Si ya hubiera dos cuentas que solo difieren en mayúsculas o espacios, normalizar violaría el UNIQUE con un
-- error poco claro. Se detiene antes, nombrando los correos, porque decidir cuál cuenta conservar (y qué hacer
-- con sus proyectos) es una decisión humana, no de una migración.
DO $$
DECLARE
    duplicados TEXT;
BEGIN
    SELECT string_agg(normalizado, ', ')
    INTO duplicados
    FROM (
        SELECT lower(btrim(email)) AS normalizado
        FROM usuario
        GROUP BY lower(btrim(email))
        HAVING count(*) > 1
    ) d;

    IF duplicados IS NOT NULL THEN
        RAISE EXCEPTION 'Hay cuentas que solo difieren en mayúsculas o espacios del email: %. Unificarlas a mano antes de migrar.', duplicados;
    END IF;
END $$;

UPDATE usuario
SET email = lower(btrim(email))
WHERE email <> lower(btrim(email));

-- El UNIQUE original (usuario_email_key) se conserva: es el índice que usan las búsquedas por email exacto, que
-- son todas porque la aplicación ya consulta con el email normalizado.
CREATE UNIQUE INDEX usuario_email_lower_key ON usuario (lower(email));
