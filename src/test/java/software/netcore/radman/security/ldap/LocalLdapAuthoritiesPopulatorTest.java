package software.netcore.radman.security.ldap;

import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.ldap.authentication.LdapAuthenticationProvider;
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.entity.SystemUser;
import software.netcore.radman.data.internal.repo.SystemUserRepo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Spring's own LDAP provider with RadMan's authorities populator; only the directory is replaced, by an authenticator
 * that accepts everybody.
 */
class LocalLdapAuthoritiesPopulatorTest {

    private final SystemUserRepo systemUserRepo = mock(SystemUserRepo.class);
    private final LdapAuthenticationProvider provider = new LdapAuthenticationProvider(
            authentication -> new DirContextAdapter("uid=" + authentication.getName()),
            new LocalLdapAuthoritiesPopulator(systemUserRepo));

    @Test
    void roleOfLdapUserComesFromRadman() {
        SystemUser jane = new SystemUser();
        jane.setUsername("jane");
        jane.setAuthProvider(AuthProvider.LDAP);
        jane.setRole(Role.READ_ONLY);
        when(systemUserRepo.findByUsername("jane")).thenReturn(jane);

        Authentication result = logIn("jane");

        assertThat(result.getName()).isEqualTo("jane");
        assertThat(result.getAuthorities()).extracting("authority").containsExactly("READ_ONLY");
    }

    @Test
    void userUnknownToRadmanGetsNoRole() {
        assertThat(logIn("nobody").getAuthorities()).isEmpty();
    }

    private Authentication logIn(String username) {
        return provider.authenticate(new UsernamePasswordAuthenticationToken(username, "password"));
    }

}
