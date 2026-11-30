package eu.dtc4eu.security;

import eu.dtc4eu.user.entity.Role;
import eu.dtc4eu.user.entity.User;
import eu.dtc4eu.user.repository.UserFacilityAccessRepository;
import eu.dtc4eu.user.repository.UserTernaAccessRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataScopeServiceTest {

    @Mock
    private UserFacilityAccessRepository facilityAccessRepository;

    @Mock
    private UserTernaAccessRepository ternaAccessRepository;

    @Mock
    private CycleWriteScope cycleWriteScope;

    @InjectMocks
    private DataScopeService dataScopeService;

    @BeforeEach
    void wireCycleWriteScope() {
        dataScopeService.setCycleWriteScope(cycleWriteScope);
        org.mockito.Mockito.lenient().when(cycleWriteScope.of(org.mockito.ArgumentMatchers.any()))
                .thenReturn(CycleWriteScope.Ids.NONE);
    }

    @Test
    void adminSeesEverything() {
        DataScope scope = dataScopeService.scopeOf(principalWith(1L, Role.ADMIN));

        assertThat(scope.all()).isTrue();
        assertThat(scope.canSeeFacility(42L)).isTrue();
        assertThat(scope.canSeeTerna(7L)).isTrue();
    }

    @Test
    void researchTeamSeesEverything() {
        assertThat(dataScopeService.scopeOf(principalWith(1L, Role.RESEARCH_TEAM)).all()).isTrue();
    }

    @Test
    void internalFacilitatorSeesOnlyAssignedFacilities() {
        when(facilityAccessRepository.findFacilityIdsByUserId(5L)).thenReturn(List.of(10L, 11L));

        DataScope scope = dataScopeService.scopeOf(principalWith(5L, Role.INTERNAL_FACILITATOR));

        assertThat(scope.all()).isFalse();
        assertThat(scope.canSeeFacility(10L)).isTrue();
        assertThat(scope.canSeeFacility(99L)).isFalse();
        assertThat(scope.respondentOnly()).isFalse();
    }

    @Test
    void coordinatorSeesAssignedTernasAndTheirFacilities() {
        when(ternaAccessRepository.findTernaIdsByUserId(6L)).thenReturn(List.of(3L));
        when(ternaAccessRepository.findCoordinatorFacilityIds(6L)).thenReturn(List.of(20L, 21L, 22L));

        DataScope scope = dataScopeService.scopeOf(principalWith(6L, Role.COORDINATOR));

        assertThat(scope.canSeeTerna(3L)).isTrue();
        assertThat(scope.canSeeTerna(4L)).isFalse();
        assertThat(scope.canSeeFacility(21L)).isTrue();
        assertThat(scope.canSeeFacility(10L)).isFalse();
    }

    @Test
    void respondentWithNoAssignmentsIsRespondentOnly() {
        DataScope scope = dataScopeService.scopeOf(principalWith(9L, Role.RESPONDENT));

        assertThat(scope.all()).isFalse();
        assertThat(scope.respondentOnly()).isTrue();
        assertThat(scope.canSeeFacility(anyFacility())).isFalse();
    }

    /** Read-everything roles don't extend a writing role's reach: writes stay within the assignments. */
    @Test
    void researchTeamReadsEverywhereButWritesOnlyWhereAssigned() {
        when(facilityAccessRepository.findFacilityIdsByUserId(7L)).thenReturn(List.of(10L));
        when(cycleWriteScope.of(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new CycleWriteScope.Ids(Set.of(10L), Set.of()));

        DataScope scope = dataScopeService.scopeOf(principalWithRoles(7L, Role.RESEARCH_TEAM, Role.INTERNAL_FACILITATOR));

        assertThat(scope.canSeeFacility(99L)).isTrue();
        assertThat(scope.canWriteFacility(10L)).isTrue();
        assertThat(scope.canWriteFacility(99L)).isFalse();
        assertThat(dataScopeService.scopeOf(principalWith(1L, Role.ADMIN)).canWriteFacility(99L)).isTrue();
    }

    /** Simone, 30 Nov 2026: a past cycle's terna keeps read access but no edit rights. */
    @Test
    void coordinatorWritesOnlyThisCyclesTernas() {
        when(ternaAccessRepository.findTernaIdsByUserId(6L)).thenReturn(List.of(3L, 4L));
        when(ternaAccessRepository.findCoordinatorFacilityIds(6L)).thenReturn(List.of(20L, 30L));
        when(cycleWriteScope.of(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new CycleWriteScope.Ids(Set.of(30L), Set.of(4L)));

        DataScope scope = dataScopeService.scopeOf(principalWith(6L, Role.COORDINATOR));

        assertThat(scope.canSeeFacility(20L)).isTrue();
        assertThat(scope.canSeeTerna(3L)).isTrue();
        assertThat(scope.canWriteFacility(20L)).isFalse();
        assertThat(scope.canWriteTerna(3L)).isFalse();
        assertThat(scope.canRespondFor(20L)).isFalse();
        assertThat(scope.canWriteFacility(30L)).isTrue();
        assertThat(scope.canWriteTerna(4L)).isTrue();
    }

    @Test
    void coordinatorBuildsTernasFromItsPool() {
        when(facilityAccessRepository.findFacilityIdsByUserId(6L)).thenReturn(List.of(50L));
        when(cycleWriteScope.of(org.mockito.ArgumentMatchers.any())).thenReturn(CycleWriteScope.Ids.NONE);

        DataScope scope = dataScopeService.scopeOf(principalWith(6L, Role.COORDINATOR));

        assertThat(scope.canBuildTernaWith(50L)).isTrue();
        assertThat(scope.canWriteFacility(50L)).isFalse();
        assertThat(scope.canBuildTernaWith(51L)).isFalse();
    }

    private AppUserDetails principalWith(Long id, String roleCode) {
        User user = new User();
        user.setUsername("u" + id);
        user.setPasswordHash("x");
        Role role = new Role();
        role.setCode(roleCode);
        role.setName(roleCode);
        user.getRoles().add(role);
        AppUserDetails details = new AppUserDetails(user) {
            @Override
            public Long getId() {
                return id;
            }
        };
        return details;
    }

    private AppUserDetails principalWithRoles(Long id, String... roleCodes) {
        User user = new User();
        user.setUsername("u" + id);
        user.setPasswordHash("x");
        for (String code : roleCodes) {
            Role role = new Role();
            role.setCode(code);
            role.setName(code);
            user.getRoles().add(role);
        }
        return new AppUserDetails(user) {
            @Override
            public Long getId() {
                return id;
            }
        };
    }

    private long anyFacility() {
        return 123L;
    }
}
