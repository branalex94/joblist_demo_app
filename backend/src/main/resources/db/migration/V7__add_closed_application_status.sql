-- Estado CLOSED de las postulaciones: lo asigna el sistema cuando se cierra la oferta a la que pertenecen.

ALTER TABLE job_applications DROP CONSTRAINT job_applications_status_check;
ALTER TABLE job_applications
    ADD CONSTRAINT job_applications_status_check
    CHECK (status IN ('SUBMITTED', 'IN_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'CLOSED'));
