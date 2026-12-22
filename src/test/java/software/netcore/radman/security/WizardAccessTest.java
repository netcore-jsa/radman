package software.netcore.radman.security;

import org.junit.jupiter.api.Test;
import software.netcore.radman.support.Browser;
import software.netcore.radman.support.Browser.Response;
import software.netcore.radman.support.HttpIntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Only an administrator can open the "Add" wizard. Leaving out the button is not enough: a client can send whatever it
 * likes, with or without a button.
 */
class WizardAccessTest extends HttpIntegrationTest {

    @Test
    void administratorOpensTheWizard() {
        Browser browser = newBrowserLoggedInAs("ADMIN");
        browser.open("/login");
        int button = addButton(browser.navigate("users"));

        Response response = browser.event(button, "click");

        assertThat(response.addedElements()).containsValue("vaadin-radio-group");
    }

    /**
     * The menu of an administrator shows which component the button is. A READ_ONLY user clicks on every component of the
     * page, that one included, and calls the method that was behind the button once.
     */
    @Test
    void readOnlyUserCannotOpenTheWizard() {
        Browser administrator = newBrowserLoggedInAs("ADMIN");
        administrator.open("/login");
        int button = addButton(administrator.navigate("users"));
        Browser browser = newBrowserLoggedInAs("READ_ONLY");
        browser.open("/login");
        Response page = browser.navigate("users");
        assertThat(page.body).doesNotContain("\"Add\"");
        int lastComponent = page.addedElements().keySet().stream().mapToInt(Integer::intValue).max().getAsInt();
        assertThat(lastComponent).isGreaterThan(button);

        for (int component = 1; component <= lastComponent; component++) {
            assertNoWizard(browser.event(component, "click"));
        }
        assertNoWizard(browser.callServer(page.addedElement("menu-layout"), "add"));
    }

    private static int addButton(Response page) {
        return page.addedElement("vaadin-button", "Add");
    }

    private static void assertNoWizard(Response response) {
        assertThat(response.body).doesNotContain("vaadin-radio-group", "wizard");
    }

}
