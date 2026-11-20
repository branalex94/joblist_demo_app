-- Datos: las postulaciones abiertas de ofertas que ya estaban cerradas pasan a CLOSED, para que "una oferta
-- cerrada no tiene postulaciones abiertas" valga también para lo cerrado antes de este cambio.

UPDATE job_applications
SET status = 'CLOSED', version = version + 1
WHERE status IN ('SUBMITTED', 'IN_REVIEW')
  AND offer_id IN (SELECT id FROM job_offers WHERE status = 'CLOSED');
