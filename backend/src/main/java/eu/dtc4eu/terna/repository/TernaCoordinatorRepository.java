package eu.dtc4eu.terna.repository;

import eu.dtc4eu.terna.entity.TernaCoordinator;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TernaCoordinatorRepository extends JpaRepository<TernaCoordinator, Long> {

    List<TernaCoordinator> findByTernaId(Long ternaId);

    List<TernaCoordinator> findByTernaIdIn(Collection<Long> ternaIds);

    /**
     * Candidate coordinators named, in the cycle, as Internal Facilitator of one of
     * the facilities: rows of [full name, facility code]. Native: participation
     * belongs to facility/.
     */
    @Query(value = "select u.full_name, f.facility_code from facility_cycle_participation p"
            + " join users u on u.id = p.internal_facilitator_id"
            + " join facilities f on f.id = p.facility_id"
            + " where p.annual_cycle_id = :cycleId and p.facility_id in (:facilityIds)"
            + " and p.internal_facilitator_id in (:coordinatorIds)", nativeQuery = true)
    List<Object[]> findFacilitatorsAmong(@Param("cycleId") Long cycleId,
                                         @Param("facilityIds") Collection<Long> facilityIds,
                                         @Param("coordinatorIds") Collection<Long> coordinatorIds);

    @Modifying
    @Query("delete from TernaCoordinator tc where tc.ternaId = :ternaId")
    void deleteByTernaId(@Param("ternaId") Long ternaId);
}
