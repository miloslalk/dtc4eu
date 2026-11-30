package eu.dtc4eu.security;

import eu.dtc4eu.user.entity.Role;
import eu.dtc4eu.user.repository.UserFacilityAccessRepository;
import eu.dtc4eu.user.repository.UserTernaAccessRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

/**
 * Turns the caller's roles + access assignments into a {@link DataScope}
 * (spec §6, amended by v0.2 register §9):
 *  - SUPER_ADMIN / ADMIN / RESEARCH_TEAM / UPPER_COORDINATOR → everything
 *    ("All Cycles, all Countries, all Ternas"); only administrators also
 *    write everywhere ({@link DataScope#writeAll()})
 *  - COORDINATOR → assigned ternas + their member facilities, plus the
 *    admin-assigned facility pool it may build ternas from
 *  - INTERNAL_FACILITATOR / EVALUATOR / AUDIT_COORDINATOR → assigned facilities
 *  - RESPONDENT (only) → own responses; its assigned facilities are the ones
 *    it may answer for ({@code respondentFacilityIds}), not read
 * Multiple roles union their scopes. Out-of-scope reads must surface as 404.
 * Reads span every cycle a user was ever assigned in; writes only the selected
 * cycle's assignments ({@link CycleWriteScope}).
 */
@Service
@RequiredArgsConstructor
public class DataScopeService {

    private final UserFacilityAccessRepository facilityAccessRepository;
    private final UserTernaAccessRepository ternaAccessRepository;
    // setter-injected: a new constructor parameter would change the frozen security<->user cycle
    private CycleWriteScope cycleWriteScope;

    @Autowired
    void setCycleWriteScope(CycleWriteScope cycleWriteScope) {
        this.cycleWriteScope = cycleWriteScope;
    }

    @Transactional(readOnly = true)
    public DataScope scopeOf(AppUserDetails principal) {
        if (principal.hasAnyRole(Role.SUPER_ADMIN, Role.ADMIN)) {
            return new DataScope(principal.getId(), true, Set.of(), Set.of(), false, Set.of(), false, true,
                    Set.of(), Set.of(), Set.of());
        }
        // read-everything roles: the assignments below still bound what any writing role of theirs writes
        boolean readAll = principal.hasAnyRole(Role.RESEARCH_TEAM, Role.UPPER_COORDINATOR);

        Set<Long> facilityIds = new HashSet<>();
        Set<Long> ternaIds = new HashSet<>();

        boolean scoped = principal.hasAnyRole(Role.INTERNAL_FACILITATOR, Role.EVALUATOR, Role.AUDIT_COORDINATOR,
                Role.COORDINATOR);
        boolean respondent = !readAll && principal.hasRole(Role.RESPONDENT);
        // one lookup serves both uses (and keeps the frozen security↔user cycle unchanged)
        Set<Long> assigned = scoped || respondent
                ? Set.copyOf(facilityAccessRepository.findFacilityIdsByUserId(principal.getId()))
                : Set.of();
        if (scoped) {
            facilityIds.addAll(assigned);
        }
        if (principal.hasRole(Role.COORDINATOR)) {
            ternaIds.addAll(ternaAccessRepository.findTernaIdsByUserId(principal.getId()));
            facilityIds.addAll(ternaAccessRepository.findCoordinatorFacilityIds(principal.getId()));
        }
        Set<Long> respondentFacilityIds = respondent ? assigned : Set.of();
        CycleWriteScope.Ids write = scoped ? cycleWriteScope.of(principal) : CycleWriteScope.Ids.NONE;
        Set<Long> pool = principal.hasRole(Role.COORDINATOR) ? assigned : Set.of();

        boolean respondentOnly = !readAll && facilityIds.isEmpty() && ternaIds.isEmpty();
        return new DataScope(principal.getId(), readAll, Set.copyOf(facilityIds), Set.copyOf(ternaIds),
                respondent, respondentFacilityIds, respondentOnly, false,
                write.facilityIds(), write.ternaIds(), pool);
    }
}
