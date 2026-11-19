-- Correo empresarial opcional de contacto en las ofertas de empleo.

ALTER TABLE job_offers ADD COLUMN contact_email varchar(254);
