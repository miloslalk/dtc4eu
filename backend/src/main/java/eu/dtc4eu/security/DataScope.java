package eu.dtc4eu.security;

import java.util.Set;

/**
 * Resolved data visibility of the calling user (spec §6). {@code all} short-
 * circuits the id sets; respondent-only users see just records they created.
 * {@code respondent} marks RESPONDENT users; {@code respondentFacilityIds} are
 * the facilities they are bound to: they may answer questionnaires for them but
 * never read their data. {@code writeAll} is true for administrators only: the
 * research team and upper coordinators read everything, but a writing role
 * they also hold still writes only where its own assignments reach.
 * The read sets are cumulative over every cycle; {@code writeFacilityIds} and
 * {@code writeTernaIds} hold only the selected cycle's assignments (Simone,
 * 30 Nov 2026: edit rights end with the cycle). {@code poolFacilityIds} are the
 * admin-assigned facilities a coordinator may build ternas from.
 */
public record DataScope(Long userId, boolean all, Set<Long> facilityIds, Set<Long> ternaIds,
                        boolean respondent, Set<Long> respondentFacilityIds, boolean respondentOnly,
                        boolean writeAll, Set<Long> writeFacilityIds, Set<Long> writeTernaIds,
                        Set<Long> poolFacilityIds) {

    public boolean canSeeFacility(Long facilityId) {
        return all || facilityIds.contains(facilityId);
    }

    public boolean canSeeTerna(Long ternaId) {
        return all || ternaIds.contains(ternaId);
    }

    /**
     * Facility-module and terna writes: administrators everywhere, everyone else
     * within their assignments of the selected cycle.
     */
    public boolean canWriteFacility(Long facilityId) {
        return writeAll || writeFacilityIds.contains(facilityId);
    }

    public boolean canWriteTerna(Long ternaId) {
        return writeAll || writeTernaIds.contains(ternaId);
    }

    /** A terna may list facilities of the caller's pool or of its own ternas this cycle. */
    public boolean canBuildTernaWith(Long facilityId) {
        return canWriteFacility(facilityId) || poolFacilityIds.contains(facilityId);
    }

    /**
     * Responses may be opened for facilities in this cycle's write scope or those
     * a respondent is bound to; read-everything roles may open them anywhere.
     */
    public boolean canRespondFor(Long facilityId) {
        return all || canWriteFacility(facilityId) || respondentFacilityIds.contains(facilityId);
    }

    /** Facility-less responses: any write scope this cycle, or a respondent's own self-report. */
    public boolean canOpenResponses() {
        return all || writeAll || !writeFacilityIds.isEmpty() || !writeTernaIds.isEmpty() || respondent;
    }
}
