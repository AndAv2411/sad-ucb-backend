-- Marca de "contraseña temporal": la cuenta entra, pero no puede hacer nada hasta definir la suya.
--
-- Contexto: el sistema no tiene servicio de correo, así que no existe "olvidé mi contraseña" y hasta
-- ahora una contraseña perdida era una cuenta perdida (la única salida era crear otra cuenta, con lo
-- que la persona perdía su historial y las fases seguían apuntando al usuario viejo). Se abre
-- POST /usuarios/{id}/resetear-password: un ADMINISTRADOR genera una contraseña aleatoria, se la
-- entrega a mano, y esta columna es lo que obliga a cambiarla al entrar.
--
-- Por qué obligar y no dejarla como contraseña normal: sin ese paso el administrador queda
-- conociendo indefinidamente una credencial válida de otra persona, y este sistema existe para
-- registrar QUIÉN preparó y QUIÉN aprobó cada fase (fase.preparado_por / revisado_por). Una
-- credencial compartida vacía esa autoría. Es además lo que pide NIST SP 800-63B para un secreto
-- generado por el sistema y entregado por un tercero: tiene que ser de un solo uso.
--
-- DEFAULT FALSE y no TRUE: el backfill alcanza a todas las cuentas que ya existen, y ninguna llegó
-- a su contraseña por esta vía. Arrancarlas en TRUE encerraría a todo el mundo detrás de una
-- pantalla de cambio obligatorio por una migración, que es justo lo contrario de lo que se busca.
--
-- No lleva CHECK: BOOLEAN NOT NULL ya es su propia restricción.
--
-- OJO, para quien venga leyendo en orden: la cabecera de V21 anuncia una "migración V22" que le
-- quitaría al administrador la escritura sobre proyectos donde no es miembro. Esa migración nunca
-- existió — la regla terminó resolviéndose en ProyectoSecurity, en código, sin tocar el esquema.
-- Esta V22 es otra cosa. No hay nada que buscar.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE usuario ADD COLUMN password_temporal BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN usuario.password_temporal IS 'TRUE mientras la contraseña vigente sea la generada por un ADMINISTRADOR al restablecerla: el usuario puede iniciar sesión pero la API le responde 403 en todo salvo ver su perfil, cambiar su contraseña y cerrar sesión. Vuelve a FALSE al definir una propia (POST /auth/cambiar-password)';
