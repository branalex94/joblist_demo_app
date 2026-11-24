-- Estado REVOKED de la verificación de empresa: moderación retira una verificación vigente y la cuenta puede volver a solicitarla.
-- Para revertir: pasar antes las filas REVOKED a REJECTED y volver a crear la restricción anterior.

ALTER TABLE company_verifications DROP CONSTRAINT company_verifications_status_check;
ALTER TABLE company_verifications
    ADD CONSTRAINT company_verifications_status_check
    CHECK (status IN ('PENDING', 'VERIFIED', 'REJECTED', 'REVOKED'));
