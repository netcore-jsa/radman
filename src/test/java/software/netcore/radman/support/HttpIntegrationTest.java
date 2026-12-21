package software.netcore.radman.support;

import com.vaadin.flow.router.RouteData;
import com.vaadin.flow.server.startup.ApplicationRouteRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.servlet.ServletContext;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base class of tests that talk to the application over HTTP.
 */
public abstract class HttpIntegrationTest extends IntegrationTest {

    protected static final String PASSWORD = "Passw0rd";

    @LocalServerPort
    private int port;

    @Autowired
    private ServletContext servletContext;

    @Autowired
    private PasswordEncoder passwordEncoder;

    protected Browser newBrowser() {
        return new Browser(port);
    }

    /** A browser logged in as a new LOCAL user with the given role. */
    protected Browser newBrowserLoggedInAs(String role) {
        String username = "user-" + role;
        insertLocalUser(username, role);
        Browser browser = newBrowser();
        assertThat(browser.logIn(username, PASSWORD).location).isEqualTo("/");
        return browser;
    }

    /** Stores a LOCAL user whose password is {@link #PASSWORD}. */
    protected void insertLocalUser(String username, String role) {
        radman.update("INSERT INTO system_user (username, password, password_length, role, auth_provider)"
                + " VALUES (?, ?, ?, ?, 'LOCAL')", username, passwordEncoder.encode(PASSWORD), PASSWORD.length(), role);
    }

    /**
     * Every route of the application except the login page. Read from the running application, so that a new view is
     * covered without changing a test.
     */
    protected List<String> protectedRoutes() {
        List<String> routes = ApplicationRouteRegistry.getInstance(servletContext).getRegisteredRoutes().stream()
                .map(RouteData::getUrl)
                .filter(url -> !url.equals("login"))
                .collect(Collectors.toList());
        assertThat(routes).contains("", "users", "tutorial");
        return routes;
    }

}
