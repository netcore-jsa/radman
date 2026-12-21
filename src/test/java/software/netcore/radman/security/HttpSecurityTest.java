package software.netcore.radman.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import software.netcore.radman.support.Browser;
import software.netcore.radman.support.HttpIntegrationTest;
import software.netcore.radman.support.HttpSessions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Login, logout and page access, as a browser sees them.
 */
class HttpSecurityTest extends HttpIntegrationTest {

    @Autowired
    private HttpSessions httpSessions;

    @Test
    void everyPageSendsAnonymousVisitorToLogin() {
        for (String route : protectedRoutes()) {
            assertRedirectsToLogin(newBrowser(), "/" + route);
        }
        assertRedirectsToLogin(newBrowser(), "/no-such-page");
    }

    @Test
    void loginPageAndItsResourcesAreOpenToAnonymousVisitor() {
        assertThat(newBrowser().get("/login").body).contains("<title>Login</title>", "login-view");
        assertThat(newBrowser().get("/frontend/src/LoginView.html").status).isEqualTo(200);
        assertThat(newBrowser().get("/webjars/vaadin-button/src/vaadin-button.html").status)
                .isEqualTo(200);
        assertThat(newBrowser().get("/favicon.ico").status).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "READ_ONLY"})
    void loggedInUserOpensEveryPageWhateverTheRole(String role) {
        insertRowForEveryList();
        Browser browser = newBrowserLoggedInAs(role);

        for (String route : protectedRoutes()) {
            assertThat(browser.open("/" + route).body).as(route).contains("menu-layout");
        }
    }

    @Test
    void loginIsRecorded() {
        long before = Instant.now().getEpochSecond();

        newBrowserLoggedInAs("ADMIN");

        assertThat(radman.queryForObject("SELECT last_login_time FROM system_user", Long.class))
                .isBetween(before, Instant.now().getEpochSecond());
    }

    @Test
    void wrongCredentialsLeadBackToLoginPageWithAnError() {
        insertLocalUser("admin", "ADMIN");
        Browser browser = newBrowser();

        assertThat(browser.logIn("admin", "wrong").location).isEqualTo("/login?error");
        assertThat(browser.logIn("nobody", PASSWORD).location).isEqualTo("/login?error");
        assertThat(browser.logIn("", "").location).isEqualTo("/login?error");
        assertThat(browser.get("/login?error").status).isEqualTo(200);
        assertRedirectsToLogin(browser, "/users");
        assertThat(radman.queryForObject("SELECT last_login_time FROM system_user", Long.class)).isNull();
    }

    @Test
    void loginReturnsToTheRequestedPage() {
        insertLocalUser("admin", "ADMIN");
        Browser browser = newBrowser();
        assertRedirectsToLogin(browser, "/nas_groups");
        browser.open("/login");
        // a request the page itself makes must not replace the page to return to
        browser.get("/?v-r=heartbeat&v-uiId=0");

        assertThat(browser.logIn("admin", "wrong").location).isEqualTo("/login?error");
        assertThat(browser.logIn("admin", PASSWORD).location).isEqualTo("/nas_groups");
        assertThat(browser.open("/nas_groups").body).contains("<title>RadMan: NAS groups</title>");
    }

    @Test
    void loginChangesTheSessionId() {
        insertLocalUser("admin", "ADMIN");
        Browser browser = newBrowser();
        browser.open("/login");
        String anonymousSession = browser.cookie("JSESSIONID");
        assertThat(anonymousSession).isNotNull();

        browser.logIn("admin", PASSWORD);

        assertThat(browser.cookie("JSESSIONID")).isNotEqualTo(anonymousSession);
    }

    @Test
    void logoutUrlEndsTheSession() {
        Browser browser = newBrowserLoggedInAs("ADMIN");
        browser.open("/users");

        assertThat(browser.get("/logout").location).isEqualTo("/login");

        assertThat(browser.navigate("tutorial").body).contains("\"sessionExpired\":true");
        assertRedirectsToLogin(browser, "/users");
    }

    @Test
    void logoutButtonInTheMenuEndsTheSession() {
        Browser browser = newBrowserLoggedInAs("ADMIN");
        browser.open("/login");
        int menu = browser.navigate("users").addedElement("menu-layout");

        browser.callServer(menu, "logout");

        assertThat(browser.navigate("tutorial").body).contains("\"sessionExpired\":true");
        assertRedirectsToLogin(browser, "/users");
        assertThat(browser.logIn("user-ADMIN", PASSWORD).location).isEqualTo("/users");
    }

    @Test
    void expiredSessionAsksForLoginAndReturnsToTheSamePage() throws InterruptedException {
        Browser browser = newBrowserLoggedInAs("ADMIN");
        browser.open("/users");

        httpSessions.expireAll();

        // the client reloads the page when it reads this
        assertThat(browser.navigate("nas_groups").body).contains("\"sessionExpired\":true");
        assertRedirectsToLogin(browser, "/users");
        assertThat(browser.logIn("user-ADMIN", PASSWORD).location).isEqualTo("/users");
        assertThat(browser.open("/users").body).contains("menu-layout");
    }

    /** A list that is empty never asks the service for a page of rows. */
    private void insertRowForEveryList() {
        radman.update("INSERT INTO radius_user (username) VALUES ('john')");
        radman.update("INSERT INTO radius_group (name) VALUES ('staff')");
        radman.update("INSERT INTO radcheck_attribute (name, sensitive_data) VALUES ('Password', TRUE)");
        radman.update("INSERT INTO radreply_attribute (name, sensitive_data) VALUES ('Message', FALSE)");
        insertRadCheck("john", "Password", ":=", "a");
        insertRadGroupReply("staff", "Message", ":=", "a");
        insertRadUserGroup("john", "staff");
        radius.update("INSERT INTO nas (nasname) VALUES ('10.0.0.1')");
        radius.update("INSERT INTO radhuntgroup (groupname, nasipaddress) VALUES ('routers', '10.0.0.1')");
        radius.update("INSERT INTO radacct (acctuniqueid, username, acctstarttime) VALUES ('1', 'john', NOW())");
    }

    private static void assertRedirectsToLogin(Browser browser, String path) {
        Browser.Response response = browser.get(path);
        assertThat(response.status).as(path).isEqualTo(302);
        assertThat(response.location).as(path).isEqualTo("/login");
        assertThat(response.body).as(path).isEmpty();
    }

}
