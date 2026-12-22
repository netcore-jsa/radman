package software.netcore.radman.security;

import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import software.netcore.radman.ui.view.LoginView;

/**
 * Allows only logged in users to navigate to any view other than the login page.
 * <p>
 * {@link SecurityConfiguration} has to let internal Vaadin requests through, because the login page needs them. Such
 * a request can also ask for a change of the view, and Spring Security does not see which one.
 *
 * @since v. 1.1.0
 */
class VaadinNavigationGuard implements VaadinServiceInitListener {

    private static final long serialVersionUID = 6386206712345501713L;

    @Override
    public void serviceInit(ServiceInitEvent event) {
        // "Before leave" and not "before enter", as Vaadin fires the latter only after it created the requested view.
        // It is fired for the first navigation of a page as well.
        event.getSource().addUIInitListener(uiInitEvent ->
                uiInitEvent.getUI().addBeforeLeaveListener(VaadinNavigationGuard::requireLogin));
    }

    private static void requireLogin(BeforeLeaveEvent event) {
        if (event.getNavigationTarget() != LoginView.class && !isUserLoggedIn()) {
            event.rerouteTo(LoginView.class);
        }
    }

    private static boolean isUserLoggedIn() {
        AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated() && !trustResolver.isAnonymous(authentication);
    }

}
