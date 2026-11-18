-- Etiquetas estructuradas del perfil laboral: rango de experiencia (opcional) y tipos de habilidad.
-- Los perfiles existentes quedan sin etiquetas (NULL y sin filas); no se les asigna ninguna.

ALTER TABLE job_seeker_profiles ADD COLUMN experience_range varchar(16);

ALTER TABLE job_seeker_profiles
    ADD CONSTRAINT job_seeker_profiles_experience_range_check
    CHECK (experience_range IN ('UNDER_1', 'ONE_TO_THREE', 'THREE_TO_FIVE', 'OVER_FIVE'));

CREATE TABLE job_seeker_profile_skill_types (
    profile_id bigint NOT NULL,
    skill_type varchar(32) NOT NULL,
    CONSTRAINT job_seeker_profile_skill_types_pkey PRIMARY KEY (profile_id, skill_type),
    CONSTRAINT job_seeker_profile_skill_types_profile_fk FOREIGN KEY (profile_id) REFERENCES job_seeker_profiles (id),
    CONSTRAINT job_seeker_profile_skill_types_skill_type_check CHECK (skill_type IN (
        'FOOD_KITCHEN', 'CONSTRUCTION', 'CUSTOMER_SERVICE_SALES', 'TRANSPORT_DELIVERY', 'TECHNICAL_TRADES',
        'CARE_HOME', 'ADMIN_ACCOUNTING', 'BEAUTY', 'SECURITY', 'EDUCATION', 'OTHER', 'NONE'))
);

CREATE INDEX job_seeker_profile_skill_types_skill_type_idx ON job_seeker_profile_skill_types (skill_type);
