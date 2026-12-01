package eu.dtc4eu;

import eu.dtc4eu.security.dto.AuthDtos.TokenResponse;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Simone's answers of 30 Nov 2026 (WhatsApp): coordinators, Internal
 * Facilitators and audit staff edit only in the cycle that assigns them (reads
 * of earlier cycles stay); nobody is both the Internal Facilitator of a facility
 * and a coordinator of its terna; Super Admin ranks above Admin.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SuppressWarnings({"unchecked", "rawtypes"})
class SimoneAnswers30IT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private JdbcTemplate jdbc;

    /** The earlier cycle; the later one is the platform's current cycle (V3), used without a header. */
    private static Long pastCycleId;
    private static List<Long> facilities;
    private static final Map<String, Long> users = new HashMap<>();
    private static Long standardId;

    private HttpHeaders headersOf(String username, String password) {
        TokenResponse tokens = rest.postForEntity("/api/v1/auth/login",
                Map.of("username", username, "password", password), TokenResponse.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokens.accessToken());
        return headers;
    }

    private HttpHeaders admin() {
        return headersOf("admin", "Dtc4eu!Admin2026");
    }

    private HttpHeaders as(String username) {
        return headersOf(username, username + "Pass!2026");
    }

    private static HttpHeaders inPastCycle(HttpHeaders headers) {
        headers.set("X-Cycle-Id", String.valueOf(pastCycleId));
        return headers;
    }

    private Long createUser(String username, List<String> roles) {
        ResponseEntity<Map> created = rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", username, "fullName", "User " + username, "password", username + "Pass!2026",
                "roles", roles), admin()), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((Number) created.getBody().get("id")).longValue();
        users.put(username, id);
        return id;
    }

    private List<Long> createFacilities(String... codes) {
        List<Long> ids = new ArrayList<>();
        for (String code : codes) {
            ids.add(((Number) rest.exchange("/api/v1/facilities", HttpMethod.POST, new HttpEntity<>(Map.of(
                    "facilityCode", code, "facilityType", "GA", "name", code), admin()), Map.class)
                    .getBody().get("id")).longValue());
        }
        return ids;
    }

    private ResponseEntity<Map> nameFacilitator(Long facilityId, Long facilitatorId, HttpHeaders headers) {
        return rest.exchange("/api/v1/facilities/" + facilityId + "/participation", HttpMethod.POST,
                new HttpEntity<>(Map.of("activity", "VISITING_TERNA", "internalFacilitatorId", facilitatorId),
                        headers), Map.class);
    }

    private ResponseEntity<Map> createTerna(String code, List<Long> facilityIds, Long coordinatorId,
                                            HttpHeaders headers) {
        Map<String, Object> body = new HashMap<>();
        body.put("ternaCode", code);
        body.put("ternaType", "GAS");
        body.put("facilityIds", facilityIds);
        body.put("coordinatorIds", List.of(coordinatorId));
        return rest.exchange("/api/v1/ternas", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
    }

    private ResponseEntity<Map> saveQcnc(Long facilityId, String administrationType, HttpHeaders headers) {
        return rest.exchange("/api/v1/facilities/" + facilityId + "/qcnc-standards/" + administrationType,
                HttpMethod.PUT, new HttpEntity<>(Map.of("results",
                        List.of(Map.of("standardId", standardId, "conformity", "C"))), headers), Map.class);
    }

    private ResponseEntity<Map> addMember(Long facilityId, String code, HttpHeaders headers) {
        return rest.exchange("/api/v1/facilities/" + facilityId + "/members", HttpMethod.POST,
                new HttpEntity<>(Map.of("memberCode", code, "category", "FAMILY"), headers), Map.class);
    }

    /**
     * Earlier cycle: coordinator C runs the terna of facility F with X as its
     * Internal Facilitator. Current cycle: D runs F's terna and Y facilitates F.
     */
    @Test
    @Order(1)
    void setUpTwoCyclesWithDifferentStaff() {
        ResponseEntity<Map> cycle = rest.exchange("/api/v1/cycles", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "2024-2025"), admin()), Map.class);
        assertThat(cycle.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        pastCycleId = ((Number) cycle.getBody().get("id")).longValue();

        facilities = createFacilities("S30-F1", "S30-F2", "S30-F3");
        createUser("s30coordc", List.of("COORDINATOR"));
        createUser("s30coordd", List.of("COORDINATOR"));
        createUser("s30facilx", List.of("INTERNAL_FACILITATOR"));
        createUser("s30facily", List.of("INTERNAL_FACILITATOR"));

        assertThat(nameFacilitator(facilities.get(0), users.get("s30facilx"), inPastCycle(admin()))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(createTerna("S30", facilities, users.get("s30coordc"), inPastCycle(admin()))
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);

        assertThat(nameFacilitator(facilities.get(0), users.get("s30facily"), admin()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(createTerna("S30", facilities, users.get("s30coordd"), admin()).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        List<Map<String, Object>> standards = (List<Map<String, Object>>) rest.exchange(
                "/api/v1/facilities/" + facilities.get(0) + "/qcnc-standards", HttpMethod.GET,
                new HttpEntity<>(admin()), Map.class).getBody().get("standards");
        standardId = ((Number) standards.get(0).get("id")).longValue();
    }

    /** "Editing rights are limited to the current annual cycle" — for Terna Coordinators. */
    @Test
    @Order(2)
    void aPastCoordinatorReadsButNoLongerEdits() {
        Long f = facilities.get(0);
        HttpHeaders c = as("s30coordc");

        assertThat(rest.exchange("/api/v1/facilities/" + f, HttpMethod.GET, new HttpEntity<>(c), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(saveQcnc(f, "TERNA_COORDINATOR_OWN", c).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(saveQcnc(f, "TERNA_COORDINATOR_DELEGATION", c).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(jdbc.queryForObject("select count(*) from qcnc_assessments where facility_id = ?"
                + " and administered_by = ?", Integer.class, f, users.get("s30coordc"))).isZero();

        // the current coordinator edits; the past one still edits its own (open) cycle
        assertThat(saveQcnc(f, "TERNA_COORDINATOR_OWN", as("s30coordd")).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(saveQcnc(f, "TERNA_COORDINATOR_OWN", inPastCycle(as("s30coordc"))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    /** The same for Internal Facilitators: members, participation flags and the QCNC self-assessment. */
    @Test
    @Order(3)
    void aPastFacilitatorReadsButNoLongerEdits() {
        Long f = facilities.get(0);
        HttpHeaders x = as("s30facilx");

        assertThat(rest.exchange("/api/v1/facilities/" + f + "/members", HttpMethod.GET, new HttpEntity<>(x),
                List.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(addMember(f, "S30-M1", x).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(saveQcnc(f, "INTERNAL_FACILITATOR", x).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(addMember(f, "S30-M1", as("s30facily")).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(addMember(f, "S30-M2", inPastCycle(x)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    /** Draft responses: the past facilitator reads the facility's drafts but neither opens nor edits one. */
    @Test
    @Order(4)
    void aPastFacilitatorCannotOpenOrEditDraftResponses() {
        Long f = facilities.get(0);
        List<Map<String, Object>> questionnaires = rest.exchange("/api/v1/questionnaires", HttpMethod.GET,
                new HttpEntity<>(admin()), List.class).getBody();
        Number dtcroId = (Number) questionnaires.stream().filter(q -> "DTCRO".equals(q.get("code"))).findFirst()
                .orElseThrow().get("id");
        List<Map<String, Object>> forms = (List<Map<String, Object>>) rest.exchange("/api/v1/questionnaires/"
                + dtcroId, HttpMethod.GET, new HttpEntity<>(admin()), Map.class).getBody().get("forms");
        Number staffFormId = (Number) forms.stream().filter(form -> "STAFF".equals(form.get("formCode")))
                .findFirst().orElseThrow().get("id");
        Map<String, Object> open = Map.of("questionnaireId", dtcroId, "formId", staffFormId, "facilityId", f,
                "subjectCode", "S30-R1");

        assertThat(rest.exchange("/api/v1/responses", HttpMethod.POST, new HttpEntity<>(open, as("s30facilx")),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ResponseEntity<Map> draft = rest.exchange("/api/v1/responses", HttpMethod.POST,
                new HttpEntity<>(open, as("s30facily")), Map.class);
        assertThat(draft.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String url = "/api/v1/responses/" + draft.getBody().get("id");

        assertThat(rest.exchange(url, HttpMethod.GET, new HttpEntity<>(as("s30facilx")), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(rest.exchange(url, HttpMethod.PUT, new HttpEntity<>(Map.of("facilityId", f,
                "subjectCode", "S30-R9"), as("s30facilx")), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** "When the Annual Cycle closes, they can no longer make changes" — even in their own cycle. */
    @Test
    @Order(5)
    void closingTheCycleEndsItsEditRights() {
        rest.exchange("/api/v1/cycles/" + pastCycleId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("status", "CLOSED"), admin()), Map.class);

        assertThat(addMember(facilities.get(0), "S30-M3", inPastCycle(as("s30facilx"))).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(saveQcnc(facilities.get(0), "TERNA_COORDINATOR_OWN", inPastCycle(as("s30coordc")))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    /** Audit coordinators follow the same rule: an audit of the current cycle grants edits there only. */
    @Test
    @Order(6)
    void auditCoordinatorsEditOnlyWhereTheyAuditThisCycle() {
        Long auditCoordinator = createUser("s30audit", List.of("AUDIT_COORDINATOR"));
        Long audited = facilities.get(1);
        ResponseEntity<Map> audit = rest.exchange("/api/v1/audits", HttpMethod.POST,
                new HttpEntity<>(Map.of("auditCode", "S30A", "facilityId", audited, "auditType", "SIMPLE",
                        "renewalNumber", 1, "coordinatorIds", List.of(auditCoordinator),
                        "evaluatorIds", List.of()), admin()), Map.class);
        assertThat(audit.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        assertThat(saveQcnc(audited, "TERNA_COORDINATOR_OWN", as("s30audit")).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        // a manual facility grant gives read access but no edits without an audit this cycle
        jdbc.update("insert into user_facility_access (user_id, facility_id) values (?, ?)",
                auditCoordinator, facilities.get(2));
        assertThat(rest.exchange("/api/v1/facilities/" + facilities.get(2), HttpMethod.GET,
                new HttpEntity<>(as("s30audit")), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(saveQcnc(facilities.get(2), "TERNA_COORDINATOR_OWN", as("s30audit")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** "No one can simultaneously be an Internal Facilitator and a Coordinator of the same Terna." */
    @Test
    @Order(7)
    void nobodyFacilitatesAFacilityOfATernaTheyCoordinate() {
        List<Long> group = createFacilities("S30-G1", "S30-G2", "S30-G3");
        Long dual = createUser("s30dual", List.of("COORDINATOR", "INTERNAL_FACILITATOR"));

        // facilitator first: the terna refuses them as coordinator
        assertThat(nameFacilitator(group.get(0), dual, admin()).getStatusCode()).isEqualTo(HttpStatus.OK);
        ResponseEntity<Map> terna = createTerna("S30G", group, dual, admin());
        assertThat(terna.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((String) terna.getBody().get("message")).contains("Internal Facilitator of S30-G1");

        // coordinator first: participation refuses them as facilitator
        List<Long> other = createFacilities("S30-H1", "S30-H2", "S30-H3");
        Long dual2 = createUser("s30dual2", List.of("COORDINATOR", "INTERNAL_FACILITATOR"));
        assertThat(createTerna("S30H", other, dual2, admin()).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ResponseEntity<Map> named = nameFacilitator(other.get(1), dual2, admin());
        assertThat(named.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((String) named.getBody().get("message")).contains("coordinates this facility's terna");
    }

    /** Data that predates the rule: the facility's own facilitator never fills in the coordinators' view. */
    @Test
    @Order(8)
    void legacyDualAssignmentCannotEnterTheCoordinatorsView() {
        Long dual2 = users.get("s30dual2");
        Long facility = jdbc.queryForObject("select id from facilities where facility_code = 'S30-H1'", Long.class);
        Long currentCycle = jdbc.queryForObject("select annual_cycle_id from ternas where terna_code = 'S30H'",
                Long.class);
        jdbc.update("insert into facility_cycle_participation (facility_id, annual_cycle_id, activity,"
                + " internal_facilitator_id) values (?, ?, 'VISITING_TERNA', ?)", facility, currentCycle, dual2);

        assertThat(saveQcnc(facility, "TERNA_COORDINATOR_OWN", as("s30dual2")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(saveQcnc(facility, "INTERNAL_FACILITATOR", as("s30dual2")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    /** "The Super Administrator should be superior to the Administrator." */
    @Test
    @Order(9)
    void onlyASuperAdminGrantsOrChangesSuperAdmin() {
        createUser("s30admin", List.of("ADMIN"));
        HttpHeaders plainAdmin = as("s30admin");
        Long superAdminId = jdbc.queryForObject("select id from users where username = 'admin'", Long.class);

        ResponseEntity<Map> grant = rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", "s30super", "fullName", "Would-be Super", "password", "s30superPass!2026",
                "roles", List.of("SUPER_ADMIN")), plainAdmin), Map.class);
        assertThat(grant.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        Map<String, Object> reset = new HashMap<>(Map.of("fullName", "Platform Admin",
                "roles", List.of("SUPER_ADMIN"), "password", "Hijacked!Pass2026"));
        assertThat(rest.exchange("/api/v1/users/" + superAdminId, HttpMethod.PUT,
                new HttpEntity<>(reset, plainAdmin), Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Map<String, Object> demote = new HashMap<>(Map.of("fullName", "Platform Admin", "roles", List.of("ADMIN")));
        assertThat(rest.exchange("/api/v1/users/" + superAdminId, HttpMethod.PUT,
                new HttpEntity<>(demote, plainAdmin), Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(headersOf("admin", "Dtc4eu!Admin2026")).isNotNull(); // password unchanged

        // an Admin still manages everyone else; a Super Admin grants the role
        createUser("s30plain", List.of("RESEARCH_TEAM"));
        Long plainId = users.get("s30plain");
        assertThat(rest.exchange("/api/v1/users/" + plainId, HttpMethod.PUT, new HttpEntity<>(Map.of(
                "fullName", "Renamed", "roles", List.of("RESEARCH_TEAM")), plainAdmin), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(rest.exchange("/api/v1/users/" + plainId, HttpMethod.PUT, new HttpEntity<>(Map.of(
                "fullName", "Renamed", "roles", List.of("SUPER_ADMIN")), admin()), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }
}
