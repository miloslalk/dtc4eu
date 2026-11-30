package eu.dtc4eu.security;

import eu.dtc4eu.user.entity.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/**
 * What a scoped role may edit in the selected cycle (Simone, 30 Nov 2026): a
 * coordinator the ternas it is assigned in that cycle and their facilities, an
 * Internal Facilitator the facility that cycle's participation names them on,
 * an audit coordinator or evaluator the facilities audited with them in that
 * cycle. Assignments from other cycles keep read access only. Plain SQL keeps
 * the security slice free of new dependencies on the domain packages.
 */
@Component
@RequiredArgsConstructor
public class CycleWriteScope {

    private final NamedParameterJdbcTemplate jdbc;
    private final CycleContext cycleContext;

    public record Ids(Set<Long> facilityIds, Set<Long> ternaIds) {
        public static final Ids NONE = new Ids(Set.of(), Set.of());
    }

    public Ids of(AppUserDetails principal) {
        if (cycleContext.maybe().isEmpty()) {
            return Ids.NONE;
        }
        Long cycleId = cycleContext.requireId();
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", principal.getId())
                .addValue("cycleId", cycleId);
        Set<Long> facilityIds = new HashSet<>();
        Set<Long> ternaIds = new HashSet<>();
        if (principal.hasRole(Role.COORDINATOR)) {
            ternaIds.addAll(jdbc.queryForList("select uta.terna_id from user_terna_access uta"
                    + " join ternas t on t.id = uta.terna_id"
                    + " where uta.user_id = :userId and t.annual_cycle_id = :cycleId", params, Long.class));
            facilityIds.addAll(jdbc.queryForList("select tf.facility_id from terna_facilities tf"
                    + " join ternas t on t.id = tf.terna_id"
                    + " join user_terna_access uta on uta.terna_id = tf.terna_id"
                    + " where uta.user_id = :userId and t.annual_cycle_id = :cycleId", params, Long.class));
        }
        if (principal.hasRole(Role.INTERNAL_FACILITATOR)) {
            facilityIds.addAll(jdbc.queryForList("select p.facility_id from facility_cycle_participation p"
                    + " where p.internal_facilitator_id = :userId and p.annual_cycle_id = :cycleId",
                    params, Long.class));
        }
        if (principal.hasAnyRole(Role.AUDIT_COORDINATOR, Role.EVALUATOR)) {
            facilityIds.addAll(jdbc.queryForList("select a.facility_id from audits a"
                    + " where a.annual_cycle_id = :cycleId and ("
                    + "   exists (select 1 from audit_coordinators ac where ac.audit_id = a.id and ac.coordinator_id = :userId)"
                    + "   or exists (select 1 from audit_evaluators ae where ae.audit_id = a.id and ae.evaluator_id = :userId))",
                    params, Long.class));
        }
        return new Ids(Set.copyOf(facilityIds), Set.copyOf(ternaIds));
    }
}
