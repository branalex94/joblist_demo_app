-- Instante en que empezó la sesión (el login). Cada rotación de la credencial renovable lo hereda, de modo que el
-- tope absoluto de las sesiones privilegiadas se mide siempre desde él. DEFAULT now() permite que el código
-- anterior siga insertando filas si hay que revertir el despliegue. Las filas existentes toman su created_at.

ALTER TABLE refresh_tokens ADD COLUMN session_started_at timestamp(6) with time zone NOT NULL DEFAULT now();

UPDATE refresh_tokens SET session_started_at = created_at;
