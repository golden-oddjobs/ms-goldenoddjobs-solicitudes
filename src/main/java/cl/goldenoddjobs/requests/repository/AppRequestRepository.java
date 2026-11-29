package cl.goldenoddjobs.requests.repository;

import cl.goldenoddjobs.requests.model.AppRequest;
import cl.goldenoddjobs.requests.model.AppRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

public interface AppRequestRepository extends JpaRepository<AppRequest, Long> {

    List<AppRequest> findByStatus(AppRequestStatus status);

    List<AppRequest> findByRequesterSubOrderByCreatedAtDesc(String requesterSub);

    List<AppRequest> findByDeveloperSubOrderByCreatedAtDesc(String developerSub);

    /**
     * Atomic: only one developer can take a published request, even if two accept at the same time.
     * Returns 1 if this developer got it, 0 otherwise.
     */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update AppRequest r set r.status = :accepted, r.developerSub = :developerSub, r.acceptedAt = :now "
            + "where r.id = :id and r.status = :published")
    int accept(@Param("id") Long id,
               @Param("developerSub") String developerSub,
               @Param("now") Instant now,
               @Param("published") AppRequestStatus published,
               @Param("accepted") AppRequestStatus accepted);

    /** Only the assigned developer can mark an accepted request as delivered. Returns 1 or 0. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update AppRequest r set r.status = :delivered, r.deliveredAt = :now "
            + "where r.id = :id and r.status = :accepted and r.developerSub = :developerSub")
    int deliver(@Param("id") Long id,
                @Param("developerSub") String developerSub,
                @Param("now") Instant now,
                @Param("accepted") AppRequestStatus accepted,
                @Param("delivered") AppRequestStatus delivered);
}
