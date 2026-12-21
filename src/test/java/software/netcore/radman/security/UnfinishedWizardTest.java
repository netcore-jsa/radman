package software.netcore.radman.security;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.netcore.radman.support.Browser;
import software.netcore.radman.support.Browser.Response;
import software.netcore.radman.support.HttpIntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The wizard for new entities is not finished. Hiding its menu entry is not enough: a client can call the method behind
 * the entry without it.
 */
class UnfinishedWizardTest extends HttpIntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "READ_ONLY"})
    void nobodyCanOpenTheWizard(String role) {
        Browser browser = newBrowserLoggedInAs(role);
        browser.open("/login");
        int menu = browser.navigate("users").addedElement("menu-layout");

        Response response = browser.callServer(menu, "add");

        assertThat(response.body).doesNotContain("vaadin-dialog", "wizard", "vaadin-radio-group");
    }

}
