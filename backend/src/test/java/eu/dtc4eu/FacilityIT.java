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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * T2 acceptance (spec §7): an internal facilitator sees only their facility;
 * members recordable in the four categories with codes; participation settable
 * per cycle; list filters and CSV export work.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FacilityIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TestRestTemplate rest;

    private static Long facilityAId;
    private static Long facilityBId;
    private static List<Long> ternaAMembers;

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

    @Test
    @Order(1)
    void adminCreatesTwoFacilities() {
        ResponseEntity<Map> a = rest.exchange("/api/v1/facilities", HttpMethod.POST, new HttpEntity<>(Map.of(
                "facilityCode", "F-IT-01", "facilityType", "TC", "name", "Therapeutic Community Alpha",
                "country", "Italy", "city", "Rome"), admin()), Map.class);
        ResponseEntity<Map> b = rest.exchange("/api/v1/facilities", HttpMethod.POST, new HttpEntity<>(Map.of(
                "facilityCode", "F-GR-02", "facilityType", "GA", "name", "Group Apartment Beta",
                "country", "Greece", "city", "Athens"), admin()), Map.class);

        assertThat(a.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(b.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        facilityAId = ((Number) a.getBody().get("id")).longValue();
        facilityBId = ((Number) b.getBody().get("id")).longValue();

        // duplicate code → 409
        ResponseEntity<Map> dup = rest.exchange("/api/v1/facilities", HttpMethod.POST, new HttpEntity<>(Map.of(
                "facilityCode", "F-IT-01", "facilityType", "TC", "name", "Dup"), admin()), Map.class);
        assertThat(dup.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Order(2)
    void facilitatorScopedToFacilityASeesOnlyIt() {
        rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", "facilitatorA", "fullName", "Facilitator A", "password", "Facil1tatorA!",
                "roles", List.of("INTERNAL_FACILITATOR"), "facilityIds", List.of(facilityAId),
                "ternaIds", List.of()), admin()), Map.class);
        // edit rights come from being named for the cycle, not from the facility grant (Simone, 30 Nov 2026)
        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/participation", HttpMethod.POST,
                new HttpEntity<>(Map.of("activity", "VISITING_TERNA", "internalFacilitatorId",
                        userId("facilitatorA")), admin()), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);

        HttpHeaders facilitator = headersOf("facilitatorA", "Facil1tatorA!");

        ResponseEntity<Map> list = rest.exchange("/api/v1/facilities", HttpMethod.GET,
                new HttpEntity<>(facilitator), Map.class);
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> content = (List<Map<String, Object>>) list.getBody().get("content");
        assertThat(content).hasSize(1);
        assertThat(content.get(0).get("facilityCode")).isEqualTo("F-IT-01");

        // out-of-scope facility must be a 404, not 403 (don't reveal existence)
        ResponseEntity<Map> other = rest.exchange("/api/v1/facilities/" + facilityBId, HttpMethod.GET,
                new HttpEntity<>(facilitator), Map.class);
        assertThat(other.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Order(3)
    void participationIsSettablePerCycleAndUpserts() {
        HttpHeaders facilitator = headersOf("facilitatorA", "Facil1tatorA!");

        Long self = userId("facilitatorA");
        ResponseEntity<Map> set = rest.exchange("/api/v1/facilities/" + facilityAId + "/participation",
                HttpMethod.POST, new HttpEntity<>(Map.of("activity", "VISITING_TERNA",
                        "internalFacilitatorId", self), facilitator), Map.class);
        assertThat(set.getStatusCode()).isEqualTo(HttpStatus.OK);

        // upsert: switching activity for the same cycle replaces, not duplicates
        ResponseEntity<Map> replaced = rest.exchange("/api/v1/facilities/" + facilityAId + "/participation",
                HttpMethod.POST, new HttpEntity<>(Map.of("activity", "QUALITY_AUDIT",
                        "internalFacilitatorId", self), facilitator), Map.class);
        assertThat(replaced.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replaced.getBody().get("activity")).isEqualTo("QUALITY_AUDIT");

        ResponseEntity<Map> get = rest.exchange("/api/v1/facilities/" + facilityAId + "/participation",
                HttpMethod.GET, new HttpEntity<>(facilitator), Map.class);
        assertThat(get.getBody().get("activity")).isEqualTo("QUALITY_AUDIT");
    }

    @Test
    @Order(4)
    void membersRecordedInCategoriesWithUniqueCodesPerCycle() {
        HttpHeaders facilitator = headersOf("facilitatorA", "Facil1tatorA!");
        String base = "/api/v1/facilities/" + facilityAId + "/members";

        for (String[] member : new String[][]{{"U-001", "USER"}, {"FAM-001", "FAMILY"},
                {"PRA-001", "STAFF"}, {"MAN-001", "MANAGER"}}) {
            ResponseEntity<Map> added = rest.exchange(base, HttpMethod.POST,
                    new HttpEntity<>(Map.of("memberCode", member[0], "category", member[1]), facilitator), Map.class);
            assertThat(added.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        }

        ResponseEntity<Map> duplicate = rest.exchange(base, HttpMethod.POST,
                new HttpEntity<>(Map.of("memberCode", "U-001", "category", "USER"), facilitator), Map.class);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<List> members = rest.exchange(base, HttpMethod.GET, new HttpEntity<>(facilitator), List.class);
        assertThat(members.getBody()).hasSize(4);
    }

    @Test
    @Order(5)
    void filtersAndCsvExportWork() {
        ResponseEntity<Map> byCountry = rest.exchange("/api/v1/facilities?country=Italy", HttpMethod.GET,
                new HttpEntity<>(admin()), Map.class);
        List<Map<String, Object>> content = (List<Map<String, Object>>) byCountry.getBody().get("content");
        assertThat(content).extracting(m -> m.get("facilityCode")).contains("F-IT-01").doesNotContain("F-GR-02");

        ResponseEntity<Map> byActivity = rest.exchange("/api/v1/facilities?activity=QUALITY_AUDIT", HttpMethod.GET,
                new HttpEntity<>(admin()), Map.class);
        List<Map<String, Object>> activityContent = (List<Map<String, Object>>) byActivity.getBody().get("content");
        assertThat(activityContent).extracting(m -> m.get("facilityCode")).contains("F-IT-01");

        ResponseEntity<String> csv = rest.exchange("/api/v1/facilities/export?type=TC", HttpMethod.GET,
                new HttpEntity<>(admin()), String.class);
        assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(csv.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(csv.getBody()).contains("facility_code").contains("F-IT-01").doesNotContain("F-GR-02");
    }

    @Test
    @Order(6)
    void sagAndQcncUpsertPerCycle() {
        HttpHeaders facilitator = headersOf("facilitatorA", "Facil1tatorA!");

        ResponseEntity<Map> sag = rest.exchange("/api/v1/facilities/" + facilityAId + "/set-analysis-grid",
                HttpMethod.PUT, new HttpEntity<>(Map.of("gridVariant", "A",
                        "payload", Map.of("q1", "answer")), facilitator), Map.class);
        assertThat(sag.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> qcnc = rest.exchange("/api/v1/facilities/" + facilityAId + "/qcnc",
                HttpMethod.PUT, new HttpEntity<>(Map.of("payload", Map.of("Q1", "3", "Q2", "2")), facilitator),
                Map.class);
        assertThat(qcnc.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<List> sags = rest.exchange("/api/v1/facilities/" + facilityAId + "/set-analysis-grid",
                HttpMethod.GET, new HttpEntity<>(facilitator), List.class);
        assertThat(sags.getBody()).hasSize(1);
    }

    @Test
    @Order(7)
    void closedCycleRejectsWrites() {
        // create + close a cycle, then try to write against it via X-Cycle-Id
        ResponseEntity<Map> created = rest.exchange("/api/v1/cycles", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "2031-2032"), admin()), Map.class);
        Number closedCycleId = (Number) created.getBody().get("id");
        rest.exchange("/api/v1/cycles/" + closedCycleId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("status", "CLOSED"), admin()), Map.class);

        HttpHeaders headers = admin();
        headers.set("X-Cycle-Id", String.valueOf(closedCycleId));
        ResponseEntity<Map> write = rest.exchange("/api/v1/facilities/" + facilityAId + "/participation",
                HttpMethod.POST, new HttpEntity<>(Map.of("activity", "VISITING_TERNA"), headers), Map.class);

        assertThat(write.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat((String) write.getBody().get("message")).contains("read-only");

        // reads against the closed cycle still work
        ResponseEntity<Map> read = rest.exchange("/api/v1/facilities/" + facilityAId, HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(read.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    /**
     * Simone, 24 Nov 2026: "In the QCNC Questionnaire, items are answered only
     * with C or NC; there are no scores to assign." A score is refused; C/NC
     * marks save as before and the board reports no scores.
     */
    @Test
    @Order(8)
    @SuppressWarnings("unchecked")
    void qcncIsAnsweredWithCOrNcOnly() {
        ResponseEntity<Map> board = rest.exchange("/api/v1/facilities/" + facilityAId + "/qcnc-standards",
                HttpMethod.GET, new HttpEntity<>(admin()), Map.class);
        assertThat(board.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> standards = (List<Map<String, Object>>) board.getBody().get("standards");
        assertThat(standards).isNotEmpty(); // V11 catalogue
        Number standardId = (Number) standards.get(0).get("id");
        Number secondId = (Number) standards.get(1).get("id");
        HttpHeaders facilitator = headersOf("facilitatorA", "Facil1tatorA!");

        ResponseEntity<Map> scored = rest.exchange(
                "/api/v1/facilities/" + facilityAId + "/qcnc-standards/INTERNAL_FACILITATOR", HttpMethod.PUT,
                new HttpEntity<>(Map.of("results", List.of(Map.of(
                        "standardId", standardId, "conformity", "C", "score", 4))), facilitator), Map.class);
        assertThat(scored.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((String) scored.getBody().get("message")).contains("C or NC only");

        ResponseEntity<Map> saved = rest.exchange(
                "/api/v1/facilities/" + facilityAId + "/qcnc-standards/INTERNAL_FACILITATOR", HttpMethod.PUT,
                new HttpEntity<>(Map.of("results", List.of(
                        Map.of("standardId", standardId, "conformity", "C"),
                        Map.of("standardId", secondId, "conformity", "NC"))), facilitator), Map.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> column = ((List<Map<String, Object>>) saved.getBody().get("administrations")).stream()
                .filter(a -> "INTERNAL_FACILITATOR".equals(a.get("administrationType"))).findFirst().orElseThrow();
        assertThat((Map<String, Object>) column.get("conformityByStandard"))
                .containsEntry(String.valueOf(standardId), "C").containsEntry(String.valueOf(secondId), "NC");
        assertThat(column).doesNotContainKey("scoreByStandard");
        assertThat(saved.getBody()).doesNotContainKey("standardScores");

        // the facilitator cannot fill in the coordinators' external view of its own facility
        ResponseEntity<Map> external = rest.exchange(
                "/api/v1/facilities/" + facilityAId + "/qcnc-standards/TERNA_COORDINATOR_OWN", HttpMethod.PUT,
                new HttpEntity<>(Map.of("results", List.of(Map.of("standardId", standardId, "conformity", "C"))),
                        facilitator), Map.class);
        assertThat(external.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(jdbc.queryForObject("select count(*) from qcnc_assessments where facility_id = ?"
                + " and administration_type = 'TERNA_COORDINATOR_OWN'", Integer.class, facilityAId)).isZero();
    }

    /** Scores recorded before Simone's answer stay in the database but are no longer reported. */
    @Test
    @Order(9)
    @SuppressWarnings("unchecked")
    void qcncScoresRecordedEarlierAreNotReported() {
        jdbc.update("update qcnc_standard_results set score = 4 where assessment_id in"
                + " (select id from qcnc_assessments where facility_id = ?)", facilityAId);
        ResponseEntity<Map> board = rest.exchange("/api/v1/facilities/" + facilityAId + "/qcnc-standards",
                HttpMethod.GET, new HttpEntity<>(admin()), Map.class);
        assertThat(board.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(board.getBody()).doesNotContainKey("standardScores");
        assertThat((List<Map<String, Object>>) board.getBody().get("administrations"))
                .isNotEmpty().allSatisfy(a -> assertThat(a).doesNotContainKey("scoreByStandard"));
    }

    /**
     * Security review, 28 Nov 2026: naming the Internal Facilitator grants them the
     * facility's data, so only an administrator assigns or changes one. A facilitator
     * still saves the rest of the participation with the facilitator left as it is.
     */
    @Test
    @Order(10)
    void onlyAnAdministratorAssignsTheInternalFacilitator() {
        Long facilitatorAId = userId("facilitatorA");
        HttpHeaders facilitator = headersOf("facilitatorA", "Facil1tatorA!");
        // a named facilitator cannot remove (or replace) themselves either
        ResponseEntity<Map> self = rest.exchange("/api/v1/facilities/" + facilityAId + "/participation",
                HttpMethod.POST, new HttpEntity<>(Map.of("activity", "QUALITY_AUDIT"), facilitator), Map.class);
        assertThat(self.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/participation", HttpMethod.POST,
                new HttpEntity<>(Map.of("activity", "QUALITY_AUDIT", "internalFacilitatorId", facilitatorAId),
                        admin()), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        ResponseEntity<Map> unchanged = rest.exchange("/api/v1/facilities/" + facilityAId + "/participation",
                HttpMethod.POST, new HttpEntity<>(Map.of("activity", "VISITING_TERNA",
                        "internalFacilitatorId", facilitatorAId), facilitator), Map.class);
        assertThat(unchanged.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(unchanged.getBody().get("activity")).isEqualTo("VISITING_TERNA");
    }

    /**
     * Section N is clinical data: an Internal Facilitator sees it only for the facility
     * they facilitate, not for every facility another role of theirs can read.
     */
    @Test
    @Order(11)
    @SuppressWarnings("unchecked")
    void sectionNFollowsTheFacilityAFacilitatorFacilitates() {
        rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", "coordFacil", "fullName", "Coordinator Facilitator", "password", "CoordF4cil!",
                "roles", List.of("COORDINATOR", "INTERNAL_FACILITATOR"),
                "facilityIds", List.of(facilityAId, facilityBId), "ternaIds", List.of()), admin()), Map.class);
        HttpHeaders dualRole = headersOf("coordFacil", "CoordF4cil!");
        assertThat(sectionKeys(facilityBId, dualRole)).contains("a").doesNotContain("n");
        // coordinating facility A's terna this cycle is what lets coordFacil edit A (Simone, 30 Nov 2026)
        coordinateFacilityA("coordFacil");

        assertThat(rest.exchange("/api/v1/facilities/" + facilityBId + "/participation", HttpMethod.POST,
                new HttpEntity<>(Map.of("activity", "VISITING_TERNA", "internalFacilitatorId", userId("coordFacil")),
                        admin()), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(sectionKeys(facilityBId, dualRole)).contains("n");
        // facilitatorA (named on facility A in order 10) keeps Section N there
        assertThat(sectionKeys(facilityAId, headersOf("facilitatorA", "Facil1tatorA!"))).contains("n");
    }

    /** Closed cycles are read-only for derived data too (GPP effectiveness links, score recomputes). */
    @Test
    @Order(12)
    void closedCycleRejectsEffectivenessLinksAndCoordinatorRecomputes() {
        ResponseEntity<Map> created = rest.exchange("/api/v1/cycles", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "2033-2034"), admin()), Map.class);
        Number closedCycleId = (Number) created.getBody().get("id");
        // coordFacil coordinates facility A's terna in that cycle too, so only the closure refuses it
        HttpHeaders adminOnNew = admin();
        adminOnNew.set("X-Cycle-Id", String.valueOf(closedCycleId));
        assertThat(rest.exchange("/api/v1/ternas", HttpMethod.POST, new HttpEntity<>(Map.of(
                "ternaCode", "FIT-T1", "ternaType", "TCS", "facilityIds", ternaAMembers,
                "coordinatorIds", List.of(userId("coordFacil"), userId("coordPartner"))), adminOnNew), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        rest.exchange("/api/v1/cycles/" + closedCycleId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("status", "CLOSED"), admin()), Map.class);

        HttpHeaders adminOnClosed = admin();
        adminOnClosed.set("X-Cycle-Id", String.valueOf(closedCycleId));
        ResponseEntity<Map> link = rest.exchange("/api/v1/facilities/" + facilityAId
                        + "/document-applications/1/effectiveness", HttpMethod.PUT,
                new HttpEntity<>(Map.of("questionnaireItemId", 1), adminOnClosed), Map.class);
        assertThat(link.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        HttpHeaders coordinatorOnClosed = headersOf("coordFacil", "CoordF4cil!");
        coordinatorOnClosed.set("X-Cycle-Id", String.valueOf(closedCycleId));
        ResponseEntity<Map> recompute = rest.exchange("/api/v1/facilities/" + facilityAId
                        + "/scores/recompute?questionnaireId=1", HttpMethod.POST,
                new HttpEntity<>(coordinatorOnClosed), Map.class);
        assertThat(recompute.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    /** A non-clinical writer is served the GAS-Set without Section N; saving it neither erases nor plants rows. */
    @Test
    @Order(13)
    @SuppressWarnings("unchecked")
    void sectionNSurvivesSavesByNonClinicalWriters() {
        String grid = "/api/v1/facilities/" + facilityAId + "/set-analysis-grid";
        assertThat(rest.exchange(grid, HttpMethod.PUT, new HttpEntity<>(Map.of("gridVariant", "GAS", "payload", Map.of(
                "a2_location", "City", "n_users", List.of(Map.of("user_code", "U-01", "sex", "M", "age", 34)))),
                admin()), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);

        // coordFacil facilitates B, not A: no clinical access on A
        assertThat(rest.exchange(grid, HttpMethod.PUT, new HttpEntity<>(Map.of("gridVariant", "GAS", "payload", Map.of(
                "a2_location", "Town", "n_users", List.of(Map.of("user_code", "FAKE", "sex", "F", "age", 99)))),
                headersOf("coordFacil", "CoordF4cil!")), Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);

        Map<String, Object> gas = ((List<Map<String, Object>>) rest.exchange(grid, HttpMethod.GET,
                new HttpEntity<>(admin()), List.class).getBody()).stream()
                .filter(g -> "GAS".equals(g.get("gridVariant"))).findFirst().orElseThrow();
        Map<String, Object> payload = (Map<String, Object>) gas.get("payload");
        assertThat(payload.get("a2_location")).isEqualTo("Town");
        assertThat((List<Map<String, Object>>) payload.get("n_users")).extracting(u -> u.get("user_code"))
                .containsExactly("U-01");
    }

    /** The save response is filtered like a read: it never hands the stored Section N back to a non-clinical writer. */
    @Test
    @Order(18)
    @SuppressWarnings("unchecked")
    void savingTheGridDoesNotReturnSectionNToNonClinicalWriters() {
        ResponseEntity<Map> saved = rest.exchange("/api/v1/facilities/" + facilityAId + "/set-analysis-grid",
                HttpMethod.PUT, new HttpEntity<>(Map.of("gridVariant", "GAS", "payload", Map.of("a2_location", "Village")),
                        headersOf("coordFacil", "CoordF4cil!")), Map.class);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> payload = (Map<String, Object>) saved.getBody().get("payload");
        assertThat(payload).containsEntry("a2_location", "Village").doesNotContainKey("n_users");

        // the stored rows are still there for clinical readers
        Map<String, Object> asAdmin = ((List<Map<String, Object>>) rest.exchange("/api/v1/facilities/" + facilityAId
                + "/set-analysis-grid", HttpMethod.GET, new HttpEntity<>(admin()), List.class).getBody()).stream()
                .filter(g -> "GAS".equals(g.get("gridVariant"))).findFirst().orElseThrow();
        assertThat((Map<String, Object>) asAdmin.get("payload")).containsKey("n_users");
    }

    /** Section N follows the selected cycle: no clinical access where another cycle doesn't name you. */
    @Test
    @Order(14)
    void sectionNIsLimitedToTheCyclesThatNameTheFacilitator() {
        HttpHeaders facilitator = headersOf("facilitatorA", "Facil1tatorA!");
        facilitator.set("X-Cycle-Id", String.valueOf(cycleId("2033-2034")));
        assertThat(sectionKeys(facilityAId, facilitator)).contains("a").doesNotContain("n");
    }

    /** A closed cycle's roster can't be changed by targeting its member from an open cycle. */
    @Test
    @Order(15)
    @SuppressWarnings("unchecked")
    void closedCycleMembersCannotBeRemovedFromAnOpenCycle() {
        Number cycle = (Number) rest.exchange("/api/v1/cycles", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "2035-2036"), admin()), Map.class).getBody().get("id");
        HttpHeaders onThatCycle = admin();
        onThatCycle.set("X-Cycle-Id", String.valueOf(cycle));
        String members = "/api/v1/facilities/" + facilityAId + "/members";
        ResponseEntity<Map> added = rest.exchange(members, HttpMethod.POST,
                new HttpEntity<>(Map.of("memberCode", "CLOSED-M1", "category", "STAFF"), onThatCycle), Map.class);
        assertThat(added.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        rest.exchange("/api/v1/cycles/" + cycle, HttpMethod.PUT,
                new HttpEntity<>(Map.of("status", "CLOSED"), admin()), Map.class);

        assertThat(rest.exchange(members + "/" + added.getBody().get("id"), HttpMethod.DELETE,
                new HttpEntity<>(admin()), Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        List<Map<String, Object>> roster = rest.exchange(members, HttpMethod.GET,
                new HttpEntity<>(onThatCycle), List.class).getBody();
        assertThat(roster).extracting(m -> m.get("memberCode")).contains("CLOSED-M1");
    }

    /** Manual EP history: administrators backfill closed cycles; other assessors edit open ones only. */
    @Test
    @Order(16)
    void onlyAdministratorsBackfillManualEpsOfClosedCycles() {
        String manual = "/api/v1/facilities/" + facilityAId + "/manual-excellence-points";
        Map<String, Object> body = Map.of("cycleId", cycleId("2033-2034"), "questionnaireCode", "vivacom",
                "labels", List.of("1.2"));
        assertThat(rest.exchange(manual, HttpMethod.PUT, new HttpEntity<>(body, headersOf("coordFacil", "CoordF4cil!")),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(rest.exchange(manual, HttpMethod.PUT, new HttpEntity<>(body, admin()), List.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    /**
     * Write scope comes from the selected cycle, so a coordinator who may edit facility A
     * there cannot aim manual EPs at another open cycle through the request body.
     */
    @Test
    @Order(24)
    void manualEpsCannotTargetAnotherOpenCycle() {
        Number other = (Number) rest.exchange("/api/v1/cycles", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "2037-2038"), admin()), Map.class).getBody().get("id");
        // the open cycle in which coordFacil coordinates facility A's terna (order 11)
        Long current = jdbc.queryForObject("select t.annual_cycle_id from ternas t"
                + " join annual_cycles c on c.id = t.annual_cycle_id"
                + " where t.terna_code = 'FIT-T1' and c.status = 'OPEN'", Long.class);
        HttpHeaders coordinator = headersOf("coordFacil", "CoordF4cil!");
        coordinator.set("X-Cycle-Id", String.valueOf(current));
        String manual = "/api/v1/facilities/" + facilityAId + "/manual-excellence-points";

        assertThat(rest.exchange(manual, HttpMethod.PUT, new HttpEntity<>(Map.of("cycleId", other,
                "questionnaireCode", "vivacom", "labels", List.of("9.9")), coordinator), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(jdbc.queryForObject("select count(*) from manual_excellence_points where annual_cycle_id = ?",
                Long.class, other.longValue())).isZero();
        assertThat(rest.exchange(manual, HttpMethod.PUT, new HttpEntity<>(Map.of("cycleId", current,
                "questionnaireCode", "vivacom", "labels", List.of("1.2")), coordinator), List.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    /** A pseudonymous code's other community is named only to callers who can see that community. */
    @Test
    @Order(17)
    void memberConflictsNameOnlyVisibleCommunities() {
        assertThat(rest.exchange("/api/v1/facilities/" + facilityBId + "/members", HttpMethod.POST,
                new HttpEntity<>(Map.of("memberCode", "LEAK-S1", "category", "STAFF"), admin()), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String members = "/api/v1/facilities/" + facilityAId + "/members";
        Map<String, Object> again = Map.of("memberCode", "LEAK-S1", "category", "STAFF");

        ResponseEntity<Map> scoped = rest.exchange(members, HttpMethod.POST,
                new HttpEntity<>(again, headersOf("facilitatorA", "Facil1tatorA!")), Map.class);
        assertThat(scoped.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat((String) scoped.getBody().get("message")).contains("another community").doesNotContain("F-GR-02");
        ResponseEntity<Map> byAdmin = rest.exchange(members, HttpMethod.POST, new HttpEntity<>(again, admin()), Map.class);
        assertThat((String) byAdmin.getBody().get("message")).contains("F-GR-02 as STAFF");
    }

    /**
     * Research-team reach is read reach: a facilitator who is also a researcher writes
     * only where this cycle names them, not where a facility grant alone reaches.
     */
    @Test
    @Order(19)
    void readEverywhereRolesDoNotExtendWriteRights() {
        Long facilityCId = ((Number) rest.exchange("/api/v1/facilities", HttpMethod.POST, new HttpEntity<>(Map.of(
                "facilityCode", "F-RF-03", "facilityType", "GA", "name", "Research Facilitator Community"),
                admin()), Map.class).getBody().get("id")).longValue();
        rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", "researchFacil", "fullName", "Research Facilitator", "password", "ResF4cil!2026",
                "roles", List.of("RESEARCH_TEAM", "INTERNAL_FACILITATOR"), "facilityIds", List.of(facilityAId),
                "ternaIds", List.of()), admin()), Map.class);
        rest.exchange("/api/v1/facilities/" + facilityCId + "/participation", HttpMethod.POST,
                new HttpEntity<>(Map.of("activity", "VISITING_TERNA", "internalFacilitatorId",
                        userId("researchFacil")), admin()), Map.class);
        HttpHeaders researcher = headersOf("researchFacil", "ResF4cil!2026");

        assertThat(rest.exchange("/api/v1/facilities/" + facilityBId, HttpMethod.GET, new HttpEntity<>(researcher),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rest.exchange("/api/v1/facilities/" + facilityBId + "/members", HttpMethod.POST,
                new HttpEntity<>(Map.of("memberCode", "RF-B1", "category", "FAMILY"), researcher), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/members", HttpMethod.POST,
                new HttpEntity<>(Map.of("memberCode", "RF-A1", "category", "FAMILY"), researcher), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(rest.exchange("/api/v1/facilities/" + facilityCId + "/members", HttpMethod.POST,
                new HttpEntity<>(Map.of("memberCode", "RF-C1", "category", "FAMILY"), researcher), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    /** The facility-less GAS-Set preview hides the clinical Section N from non-clinical roles too. */
    @Test
    @Order(20)
    @SuppressWarnings("unchecked")
    void gasSetPreviewHidesSectionNFromNonClinicalRoles() {
        String preview = "/api/v1/questionnaires/instruments/gas-set/schema";
        List<Object> forFacilitator = ((List<Map<String, Object>>) rest.exchange(preview, HttpMethod.GET,
                new HttpEntity<>(headersOf("facilitatorA", "Facil1tatorA!")), Map.class).getBody().get("sections"))
                .stream().map(s -> s.get("key")).toList();
        assertThat(forFacilitator).contains("a").doesNotContain("n");
        List<Object> forAdmin = ((List<Map<String, Object>>) rest.exchange(preview, HttpMethod.GET,
                new HttpEntity<>(admin()), Map.class).getBody().get("sections")).stream().map(s -> s.get("key")).toList();
        assertThat(forAdmin).contains("n");
    }

    /** The legacy QCNC write records who administered it, like the per-standard board does. */
    @Test
    @Order(21)
    void legacyQcncWriteRecordsTheAdministrator() {
        jdbc.update("update qcnc_assessments set administered_by = null where facility_id = ?"
                + " and administration_type = 'INTERNAL_FACILITATOR'", facilityAId);
        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/qcnc", HttpMethod.PUT,
                new HttpEntity<>(Map.of("payload", Map.of("Q1", "3")), headersOf("facilitatorA", "Facil1tatorA!")),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(jdbc.queryForList("select administered_by from qcnc_assessments where facility_id = ?"
                + " and administration_type = 'INTERNAL_FACILITATOR' and administered_by is not null", Long.class,
                facilityAId)).containsOnly(userId("facilitatorA"));
    }

    /** Recomputing scores is a write: a coordinator who is also a researcher recomputes only where assigned. */
    @Test
    @Order(22)
    void scoreRecomputeNeedsWriteScope() {
        rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", "researchCoord", "fullName", "Research Coordinator", "password", "ResC00rd!2026",
                "roles", List.of("RESEARCH_TEAM", "COORDINATOR"), "facilityIds", List.of(), "ternaIds", List.of()),
                admin()), Map.class);
        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/scores/recompute?questionnaireId=1",
                HttpMethod.POST, new HttpEntity<>(headersOf("researchCoord", "ResC00rd!2026")), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** Once a facilitator is named for the cycle, another facilitator with access cannot enter their QCNC. */
    @Test
    @Order(23)
    @SuppressWarnings("unchecked")
    void onlyTheNamedFacilitatorEntersTheFacilitatorQcnc() {
        rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", "facilitatorA2", "fullName", "Second Facilitator", "password", "Facil2tatorA!",
                "roles", List.of("INTERNAL_FACILITATOR"), "facilityIds", List.of(facilityAId), "ternaIds", List.of()),
                admin()), Map.class);
        HttpHeaders other = headersOf("facilitatorA2", "Facil2tatorA!");
        Number standardId = (Number) ((List<Map<String, Object>>) rest.exchange("/api/v1/facilities/" + facilityAId
                + "/qcnc-standards", HttpMethod.GET, new HttpEntity<>(admin()), Map.class).getBody().get("standards"))
                .get(0).get("id");

        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/qcnc-standards/INTERNAL_FACILITATOR",
                HttpMethod.PUT, new HttpEntity<>(Map.of("results", List.of(Map.of("standardId", standardId,
                        "conformity", "NC"))), other), Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/qcnc", HttpMethod.PUT,
                new HttpEntity<>(Map.of("payload", Map.of("Q1", "1")), other), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(rest.exchange("/api/v1/facilities/" + facilityAId + "/qcnc-standards/INTERNAL_FACILITATOR",
                HttpMethod.PUT, new HttpEntity<>(Map.of("results", List.of(Map.of("standardId", standardId,
                        "conformity", "C"))), headersOf("facilitatorA", "Facil1tatorA!")), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private Long cycleId(String code) {
        return jdbc.queryForObject("select id from annual_cycles where code = ?", Long.class, code);
    }

    /** A TCS terna of the current cycle with facility A, coordinated by the user and a second coordinator. */
    private void coordinateFacilityA(String username) {
        List<Long> members = new java.util.ArrayList<>(List.of(facilityAId));
        ternaAMembers = members;
        for (String code : List.of("F-TC-03", "F-TC-04")) {
            members.add(((Number) rest.exchange("/api/v1/facilities", HttpMethod.POST, new HttpEntity<>(Map.of(
                    "facilityCode", code, "facilityType", "TC", "name", code), admin()), Map.class)
                    .getBody().get("id")).longValue());
        }
        Number partner = (Number) rest.exchange("/api/v1/users", HttpMethod.POST, new HttpEntity<>(Map.of(
                "username", "coordPartner", "fullName", "Coordinator Partner", "password", "CoordP4rtner!",
                "roles", List.of("COORDINATOR")), admin()), Map.class).getBody().get("id");
        assertThat(rest.exchange("/api/v1/ternas", HttpMethod.POST, new HttpEntity<>(Map.of(
                "ternaCode", "FIT-T1", "ternaType", "TCS", "facilityIds", members,
                "coordinatorIds", List.of(userId(username), partner)), admin()), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    private Long userId(String username) {
        return jdbc.queryForObject("select id from users where username = ?", Long.class, username);
    }

    @SuppressWarnings("unchecked")
    private List<Object> sectionKeys(Long facilityId, HttpHeaders headers) {
        ResponseEntity<Map> schema = rest.exchange("/api/v1/facilities/" + facilityId
                + "/set-analysis-grid/schema", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(schema.getStatusCode()).isEqualTo(HttpStatus.OK);
        return ((List<Map<String, Object>>) schema.getBody().get("sections")).stream()
                .map(s -> s.get("key")).toList();
    }
}
