package software.netcore.radman.buisness.service.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import software.netcore.radman.buisness.service.user.system.dto.RoleDto;
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.repo.SystemUserRepo;
import software.netcore.radman.security.fallback.SingleUserDetailsManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecurityServiceTest {

    private final SingleUserDetailsManager userDetailsManager = mock(SingleUserDetailsManager.class);
    private final SystemUserRepo systemUserRepo = mock(SystemUserRepo.class);
    private final SecurityService service = new SecurityService(userDetailsManager, systemUserRepo);

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void roleOfLoggedInUserComesFromItsAuthority() {
        logInWithAuthorities("ADMIN");
        assertThat(service.getLoggedUserRole()).isEqualTo(RoleDto.ADMIN);

        logInWithAuthorities("READ_ONLY");
        assertThat(service.getLoggedUserRole()).isEqualTo(RoleDto.READ_ONLY);
    }

    @Test
    void userWithoutAuthorityIsReadOnly() {
        logInWithAuthorities();

        assertThat(service.getLoggedUserRole()).isEqualTo(RoleDto.READ_ONLY);
    }

    @Test
    void fallbackAdminIsCreatedWhileThereIsNoLocalAdmin() {
        when(systemUserRepo.countByRoleAndAuthProvider(Role.ADMIN, AuthProvider.LOCAL)).thenReturn(0L);

        service.initiateFallbackUser();
        service.initiateFallbackUser();

        ArgumentCaptor<UserDetails> users = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsManager, times(2)).createUser(users.capture());
        UserDetails user = users.getAllValues().get(0);
        assertThat(user.getUsername()).matches("[a-zA-Z0-9]{6}");
        assertThat(user.getPassword()).matches("P[a-zA-Z]{8,9}");
        assertThat(user.getAuthorities()).extracting("authority").containsExactly("ADMIN");
        assertThat(users.getAllValues().get(1).getPassword()).isNotEqualTo(user.getPassword());
    }

    @Test
    void fallbackAdminIsRemovedOnceThereIsLocalAdmin() {
        when(systemUserRepo.countByRoleAndAuthProvider(Role.ADMIN, AuthProvider.LOCAL)).thenReturn(1L);

        service.initiateFallbackUser();

        verify(userDetailsManager, never()).createUser(any());
        verify(userDetailsManager).deleteUser();
    }

    private static void logInWithAuthorities(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("user", "password", authorities));
    }

}
