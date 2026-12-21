package software.netcore.radman.security.local;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.entity.SystemUser;
import software.netcore.radman.data.internal.repo.SystemUserRepo;
import software.netcore.radman.security.AuthenticationRefusedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LocalAuthenticationProviderTest {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final SystemUserRepo systemUserRepo = mock(SystemUserRepo.class);
    private final LocalAuthenticationProvider provider =
            new LocalAuthenticationProvider(systemUserRepo, passwordEncoder);

    @Test
    void rightPasswordLogsInWithTheStoredRole() {
        storeUser("reader", AuthProvider.LOCAL, "Passw0rd", Role.READ_ONLY);

        Authentication result = logIn("reader", "Passw0rd");

        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getName()).isEqualTo("reader");
        assertThat(result.getAuthorities()).extracting("authority").containsExactly("READ_ONLY");
    }

    /** An AccountStatusException stops the authentication manager, so no other provider sees the credentials. */
    @Test
    void unknownUserIsRefusedForGood() {
        assertThatThrownBy(() -> logIn("nobody", "Passw0rd"))
                .isInstanceOf(AuthenticationRefusedException.class)
                .hasMessage("Incorrect username or password");
    }

    @Test
    void wrongPasswordOfLocalUserIsRefusedByThisProvider() {
        storeUser("admin", AuthProvider.LOCAL, "Passw0rd", Role.ADMIN);

        assertThatThrownBy(() -> logIn("admin", "passw0rd")).isInstanceOf(AuthenticationException.class)
                .hasMessage("Incorrect username or password");
    }

    @Test
    void ldapUserIsLeftToTheNextProvider() {
        storeUser("jane", AuthProvider.LDAP, null, Role.ADMIN);

        assertThatThrownBy(() -> logIn("jane", "anything")).isInstanceOf(UsernameNotFoundException.class);
        assertThatThrownBy(() -> logIn("jane", "")).isInstanceOf(UsernameNotFoundException.class);
    }

    private Authentication logIn(String username, String password) {
        return provider.authenticate(new UsernamePasswordAuthenticationToken(username, password));
    }

    private void storeUser(String username, AuthProvider authProvider, String password, Role role) {
        SystemUser user = new SystemUser();
        user.setUsername(username);
        user.setAuthProvider(authProvider);
        user.setPassword(password == null ? null : passwordEncoder.encode(password));
        user.setRole(role);
        when(systemUserRepo.findByUsername(username)).thenReturn(user);
    }

}
