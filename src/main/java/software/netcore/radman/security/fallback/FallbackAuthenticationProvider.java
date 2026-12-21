package software.netcore.radman.security.fallback;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.repo.SystemUserRepo;
import software.netcore.radman.security.Constants;

import java.util.Objects;

/**
 * Logs in the fallback administrator, as long as there is no LOCAL one.
 *
 * @since v. 1.0.0
 */
@Slf4j
@RequiredArgsConstructor
public class FallbackAuthenticationProvider implements AuthenticationProvider {

    private final SingleUserDetailsManager userDetailsManager;
    private final SystemUserRepo systemUserRepo;

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        log.debug("Authenticating user = '{}', password length = '{}' character(s)",
                authentication.getPrincipal(), String.valueOf(authentication.getCredentials()).length());
        try {
            UserDetails userDetails = userDetailsManager.loadUserByUsername(String.valueOf(authentication.getPrincipal()));
            if (Objects.equals(userDetails.getUsername(), authentication.getPrincipal())
                    && Objects.equals(userDetails.getPassword(), authentication.getCredentials())) {
                if (systemUserRepo.countByRoleAndAuthProvider(Role.ADMIN, AuthProvider.LOCAL) == 0) {
                    log.debug("User '{}' authenticated successfully", authentication.getPrincipal());
                    return new UsernamePasswordAuthenticationToken(userDetails.getUsername(),
                            userDetails.getPassword(), userDetails.getAuthorities());
                }
                log.debug("Fallback user is no longer needed, removing it");
                userDetailsManager.deleteUser();
            }
        } catch (UsernameNotFoundException ignored) {
        }
        log.debug("Authentication failed. User '{}' not found", authentication.getPrincipal());
        throw new UsernameNotFoundException(Constants.AUTHENTICATION_FAILURE_MESSAGE);
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }

}
