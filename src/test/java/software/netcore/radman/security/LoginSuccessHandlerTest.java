package software.netcore.radman.security;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.ldap.authentication.LdapAuthenticationProvider;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.repo.SystemUserRepo;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoginSuccessHandlerTest {

    private final SystemUserRepo systemUserRepo = mock(SystemUserRepo.class);
    private final LoginSuccessHandler handler = new LoginSuccessHandler(systemUserRepo);

    @Test
    void loginOfLocalUserIsRecordedInEpochSeconds() throws Exception {
        when(systemUserRepo.updateLastLoginTime(eq("admin"), anyLong())).thenReturn(1);
        long before = Instant.now().getEpochSecond();

        String redirect = logIn(new UsernamePasswordAuthenticationToken("admin", "hash",
                RoleAuthority.asCollection(new RoleAuthority(Role.ADMIN))));

        assertThat(redirect).isEqualTo("/");
        ArgumentCaptor<Long> time = ArgumentCaptor.forClass(Long.class);
        verify(systemUserRepo).updateLastLoginTime(eq("admin"), time.capture());
        assertThat(time.getValue()).isBetween(before, Instant.now().getEpochSecond());
    }

    /**
     * The principal of a user authenticated by LDAP is an object, not a name, so this uses Spring's own provider.
     */
    @Test
    void loginOfLdapUserIsRecorded() throws Exception {
        LdapAuthenticationProvider ldap = new LdapAuthenticationProvider(
                authentication -> new DirContextAdapter("uid=" + authentication.getName()));

        logIn(ldap.authenticate(new UsernamePasswordAuthenticationToken("jane", "password")));

        verify(systemUserRepo).updateLastLoginTime(eq("jane"), anyLong());
    }

    @Test
    void userWithoutRowIsLoggedInAnyway() throws Exception {
        assertThat(logIn(new UsernamePasswordAuthenticationToken("fallback", "password"))).isEqualTo("/");

        verify(systemUserRepo, never()).save(any());
    }

    @Test
    void databaseFailureDoesNotPreventTheLogin() throws Exception {
        when(systemUserRepo.updateLastLoginTime(eq("admin"), anyLong())).thenThrow(new IllegalStateException());

        assertThat(logIn(new UsernamePasswordAuthenticationToken("admin", "hash"))).isEqualTo("/");
    }

    private String logIn(Authentication authentication) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest("POST", "/login"), response, authentication);
        return response.getRedirectedUrl();
    }

}
