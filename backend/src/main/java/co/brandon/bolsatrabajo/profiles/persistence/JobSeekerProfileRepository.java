package co.brandon.bolsatrabajo.profiles.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.profiles.domain.JobSeekerProfile;

public interface JobSeekerProfileRepository extends JpaRepository<JobSeekerProfile, Long> {
    java.util.Optional<JobSeekerProfile> findByAccount_Id(Long accountId);

    @Query("select p from JobSeekerProfile p where p.available = true and p.publiclyVisible = true "
            + "and (:text is null or lower(p.skills) like lower(concat('%', :text, '%')) "
            + "or lower(p.experience) like lower(concat('%', :text, '%'))) order by p.updatedAt desc")
    Page<JobSeekerProfile> searchAvailable(@Param("text") String text, Pageable pageable);
}
