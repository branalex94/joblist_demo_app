-- El identificador tributario (NIT o RUT) se guarda como número y dígito de verificación separados.
-- Las filas existentes se separan de mejor esfuerzo: sin puntos ni espacios, lo que sigue al guion final es el
-- dígito; si no hay guion, el último dígito. No hay datos reales, solo bases de desarrollo.

ALTER TABLE company_verifications ADD COLUMN check_digit varchar(1);

UPDATE company_verifications
SET check_digit = CASE
        WHEN regexp_replace(tax_id, '[^0-9-]', '', 'g') ~ '^[0-9]+-[0-9]$'
            THEN right(regexp_replace(tax_id, '[^0-9-]', '', 'g'), 1)
        ELSE coalesce(nullif(right(regexp_replace(tax_id, '[^0-9]', '', 'g'), 1), ''), '0')
    END,
    tax_id = CASE
        WHEN regexp_replace(tax_id, '[^0-9-]', '', 'g') ~ '^[0-9]+-[0-9]$'
            THEN split_part(regexp_replace(tax_id, '[^0-9-]', '', 'g'), '-', 1)
        ELSE left(regexp_replace(tax_id, '[^0-9]', '', 'g'),
                  greatest(length(regexp_replace(tax_id, '[^0-9]', '', 'g')) - 1, 0))
    END;

ALTER TABLE company_verifications ALTER COLUMN check_digit SET NOT NULL;
