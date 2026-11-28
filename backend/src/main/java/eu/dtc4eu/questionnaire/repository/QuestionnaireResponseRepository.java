package eu.dtc4eu.questionnaire.repository;

import eu.dtc4eu.questionnaire.entity.QuestionnaireResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuestionnaireResponseRepository
        extends JpaRepository<QuestionnaireResponse, Long>, JpaSpecificationExecutor<QuestionnaireResponse> {

    List<QuestionnaireResponse> findByFacilityIdAndAnnualCycleIdAndQuestionnaireIdAndStatus(
            Long facilityId, Long annualCycleId, Long questionnaireId, QuestionnaireResponse.Status status);

    long countByFacilityIdAndAnnualCycleIdAndQuestionnaireIdAndRespondentCategoryAndStatus(
            Long facilityId, Long annualCycleId, Long questionnaireId,
            QuestionnaireResponse.RespondentCategory respondentCategory, QuestionnaireResponse.Status status);

    boolean existsByQuestionnaireId(Long questionnaireId);

    /** Existing responses of the given subject codes on one form in one cycle (import duplicate check). */
    List<QuestionnaireResponse> findByAnnualCycleIdAndFormIdAndSubjectCodeIn(Long annualCycleId, Long formId,
                                                                            Collection<String> subjectCodes);

    /**
     * The facility's pseudonymous member roster for a cycle (import "unknown subject code" check).
     * Native SQL keeps the questionnaire domain free of a Java dependency on the facility entities.
     */
    @Query(value = "select m.member_code from facility_members m"
            + " where m.facility_id = :facilityId and m.annual_cycle_id = :cycleId", nativeQuery = true)
    List<String> findRosterCodes(@Param("facilityId") Long facilityId,
                                 @Param("cycleId") Long cycleId);

    /**
     * Where else a pseudonymous code takes part in a cycle: its responses and
     * member-register entries in other facilities, as (facility_code, category, facility_id).
     * Native SQL keeps the questionnaire domain free of the facility entities.
     */
    @Query(value = "select f.facility_code, x.category, x.facility_id from ("
            + " select r.facility_id, r.respondent_category as category from questionnaire_responses r"
            + "  where r.annual_cycle_id = :cycleId and upper(r.subject_code) = upper(:code)"
            + "    and r.facility_id is not null and r.facility_id <> :facilityId and r.id <> :excludeId"
            + " union"
            + " select m.facility_id, m.category from facility_members m"
            + "  where m.annual_cycle_id = :cycleId and upper(m.member_code) = upper(:code)"
            + "    and m.facility_id <> :facilityId"
            + ") x join facilities f on f.id = x.facility_id order by 1", nativeQuery = true)
    List<Object[]> findOtherCommunities(@Param("cycleId") Long cycleId, @Param("code") String code,
                                        @Param("facilityId") Long facilityId, @Param("excludeId") Long excludeId);

    @Query(value = "select f.facility_code from facilities f where f.id = :id",
            nativeQuery = true)
    Optional<String> findFacilityCode(@Param("id") Long id);

    /** All facility id → code pairs, for exports (native: no Java dependency on the facility entities). */
    @Query(value = "select f.id, f.facility_code from facilities f", nativeQuery = true)
    List<Object[]> findAllFacilityCodes();

    /** A respondent's own responses in a cycle — the status of their assigned tasks (spec COL-03). */
    List<QuestionnaireResponse> findByCreatedByAndAnnualCycleId(Long createdBy, Long annualCycleId);

    long countByFacilityIdAndAnnualCycleIdAndRespondentCategoryAndStatus(
            Long facilityId, Long annualCycleId,
            QuestionnaireResponse.RespondentCategory respondentCategory, QuestionnaireResponse.Status status);
}
