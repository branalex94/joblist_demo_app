package co.brandon.bolsatrabajo.profiles.persistence;

import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.JobSeekerProfile;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;

public interface JobSeekerProfileRepository extends JpaRepository<JobSeekerProfile, Long> {
    java.util.Optional<JobSeekerProfile> findByAccount_Id(Long accountId);

    /**
     * Búsqueda pública. Cada filtro opcional se pasa como un booleano de «filtro activo» más una lista que nunca
     * está vacía (cuando el filtro está inactivo lleva un valor marcador que no se evalúa): así PostgreSQL nunca
     * recibe un parámetro nulo sin tipo ni {@code IN ()} vacío. Los tipos usan {@code exists} para que un perfil
     * con varios tipos coincidentes cuente y aparezca una sola vez.
     */
    @Query("select p from JobSeekerProfile p where p.available = true and p.publiclyVisible = true "
            + "and (:text = '' or lower(p.skills) like lower(concat('%', :text, '%')) "
            + "or lower(p.experience) like lower(concat('%', :text, '%'))) "
            + "and (:filterRanges = false or p.experienceRange in :ranges) "
            + "and (:filterSkills = false or exists (select 1 from p.skillTypes t where t in :skills))")
    Page<JobSeekerProfile> searchAvailable(@Param("text") String text,
            @Param("filterRanges") boolean filterRanges, @Param("ranges") Collection<ExperienceRange> ranges,
            @Param("filterSkills") boolean filterSkills, @Param("skills") Collection<SkillType> skills,
            Pageable pageable);
}
