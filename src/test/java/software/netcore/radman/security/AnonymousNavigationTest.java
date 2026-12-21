package software.netcore.radman.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.netcore.radman.support.Browser;
import software.netcore.radman.support.Browser.Response;
import software.netcore.radman.support.HttpIntegrationTest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The login page gives an anonymous visitor a Vaadin session, through which any route can be requested without a page
 * request that Spring Security would see.
 */
class AnonymousNavigationTest extends HttpIntegrationTest {

    @BeforeEach
    void insertActiveSession() {
        radius.update("INSERT INTO radacct (acctuniqueid, username, acctstarttime) VALUES ('1', 'victim', NOW())");
    }

    @Test
    void anonymousVisitorCannotNavigateToAnyPage() {
        for (String route : protectedRoutes()) {
            Browser browser = newBrowser();
            browser.open("/login");

            Response response = browser.navigate(route);

            assertThat(response.addedElements().values()).as("elements shown for route '%s'", route)
                    .doesNotContain("menu-layout", "vaadin-grid", "vaadin-button", "div");
            assertThat(response.body).as(route).doesNotContain("victim", "probe content", "RadMan:");
        }
    }

    @Test
    void pageRequestedByAnonymousVisitorIsNotEvenCreated() {
        Browser browser = newBrowser();
        browser.open("/login");
        int before = ProbeView.INSTANCES.get();

        browser.navigate("test-probe");

        assertThat(ProbeView.INSTANCES.get()).isEqualTo(before);
    }

    @ParameterizedTest
    @ValueSource(strings = {"uidl", "heartbeat", "push"})
    void pageAddressMarkedAsInternalRequestShowsNothing(String type) {
        Browser browser = newBrowser();
        browser.open("/login");

        for (String route : protectedRoutes()) {
            for (String uiId : new String[]{"", "&v-uiId=0", "&v-uiId=9"}) {
                assertThat(browser.get("/" + route + "?v-r=" + type + uiId).body).as(route)
                        .doesNotContain("menu-layout", "vaadin-grid", "victim", "RadMan:");
            }
        }
    }

    /**
     * Node ids depend only on what the page did before, so the calls that work for an administrator can be repeated
     * literally by an anonymous visitor.
     */
    @Test
    void anonymousVisitorCannotRepeatTheCallsThatChangeAccountingRecords() {
        List<Function<Browser, Response>> calls = new ArrayList<>();
        Browser admin = newBrowserLoggedInAs("ADMIN");
        admin.open("/login");
        Response view = record(calls, admin, browser -> browser.navigate("tutorial"));
        int grid = view.addedElement("vaadin-grid");
        int openDialog = view.addedElement("vaadin-button", "Set Acct Stop Time");
        record(calls, admin, browser -> browser.callServer(grid, "setRequestedRange", 0, 50));
        record(calls, admin, browser -> browser.callServer(grid, "select", "1"));
        Response dialog = record(calls, admin, browser -> browser.event(openDialog, "click"));
        int now = dialog.addedElement("vaadin-checkbox", "Now");
        int set = dialog.addedElement("vaadin-button", "Set");
        record(calls, admin, browser -> browser.setProperty(now, "checked", true));
        record(calls, admin, browser -> browser.event(set, "click"));
        assertThat(stoppedSessions()).as("stopped by the administrator").isEqualTo(1);

        radius.update("UPDATE radacct SET acctstoptime = NULL");
        Browser visitor = newBrowser();
        visitor.open("/login");
        StringBuilder seen = new StringBuilder();
        for (Function<Browser, Response> call : calls) {
            seen.append(call.apply(visitor).body);
        }

        assertThat(stoppedSessions()).as("stopped by the visitor").isZero();
        assertThat(seen.toString()).doesNotContain("victim");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "READ_ONLY"})
    void loggedInUserNavigatesToEveryPageWhateverTheRole(String role) {
        Browser browser = newBrowserLoggedInAs(role);

        for (String route : protectedRoutes()) {
            browser.open("/login");
            assertThat(browser.navigate(route).addedElements().values()).as(route).contains("menu-layout");
        }
    }

    @Test
    void pageOpenedBeforeTheLoginWorksAfterIt() {
        insertLocalUser("admin", "ADMIN");
        Browser browser = newBrowser();
        browser.open("/login");
        assertThat(browser.navigate("users").addedElements().values()).doesNotContain("menu-layout");

        browser.logIn("admin", PASSWORD);

        assertThat(browser.navigate("users").addedElements().values()).contains("menu-layout", "vaadin-grid");
    }

    private int stoppedSessions() {
        return radius.queryForObject("SELECT COUNT(*) FROM radacct WHERE acctstoptime IS NOT NULL", Integer.class);
    }

    private static Response record(List<Function<Browser, Response>> calls, Browser browser,
                                   Function<Browser, Response> call) {
        calls.add(call);
        return call.apply(browser);
    }

}
