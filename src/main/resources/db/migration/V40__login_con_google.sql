-- Inicio de sesión con Google (OpenID Connect), 2026-09-30.
--
-- google_sub es el identificador de la cuenta de Google (claim "sub" del ID token): estable aunque la persona cambie
-- de correo, y por eso la cuenta se reconoce por él y no por el email. Hasta 255 caracteres ASCII según Google.
--
-- password_hash deja de ser obligatoria: quien se registra con Google no tiene contraseña. Pero toda cuenta tiene que
-- tener al menos una forma de entrar, y eso lo garantiza la base, no solo el servicio: una fila sin contraseña ni
-- Google sería una cuenta a la que nadie puede acceder.

ALTER TABLE usuario ADD COLUMN google_sub VARCHAR(255);
ALTER TABLE usuario ADD CONSTRAINT uq_usuario_google_sub UNIQUE (google_sub);

ALTER TABLE usuario ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE usuario ADD CONSTRAINT chk_usuario_forma_de_entrar
    CHECK (password_hash IS NOT NULL OR google_sub IS NOT NULL);
