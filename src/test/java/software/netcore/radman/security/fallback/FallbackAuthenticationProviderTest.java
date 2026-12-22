package software.netcore.radman.security.fallback;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.repo.SystemUserRepo;
import software.netcore.radman.security.RoleAuthority;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class FallbackAuthenticationProviderTest {

    private final SingleUserDetailsManager manager = new SingleUserDetailsManagerImpl();
    private final FallbackAuthenticationProvider provider = new FallbackAuthenticationProvider(
            manager, mock(SystemUserRepo.class));

    @Test
    void generatedCredentialsLogInAsAdmin() {
        createUser("abc123", "Psecret");

        Authentication result = logIn("abc123", "Psecret");

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getName()).isEqualTo("abc123");
        assertThat(result.getAuthorities()).extracting("authority").containsExactly("ADMIN");
    }

    @Test
    void anyOtherCredentialsAreLeftToTheNextProvider() {
        assertRefused("abc123", "Psecret");

        createUser("abc123", "Psecret");
        assertRefused("abc123", "psecret");
        assertRefused("ABC123", "Psecret");
        assertRefused("", "");
    }

    @Test
    void newCredentialsReplaceTheOldOnes() {
        createUser("first", "Pfirst");
        createUser("second", "Psecond");

        assertRefused("first", "Pfirst");
        assertThat(logIn("second", "Psecond").isAuthenticated()).isTrue();
    }

    @Test
    void deletedUserCannotLogIn() {
        createUser("abc123", "Psecret");
        manager.deleteUser();

        assertRefused("abc123", "Psecret");
    }

    private void createUser(String username, String password) {
        manager.createUser(new User(username, password, RoleAuthority.asCollection(new RoleAuthority(Role.ADMIN))));
    }

    private Authentication logIn(String username, String password) {
        return provider.authenticate(new UsernamePasswordAuthenticationToken(username, password));
    }

    /** UsernameNotFoundException, unlike an AccountStatusException, lets the authentication manager continue. */
    private void assertRefused(String username, String password) {
        assertThatThrownBy(() -> logIn(username, password)).isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("Incorrect username or password");
    }

}
