package software.netcore.radman.browser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Only the login form asks for the credentials of the person at the keyboard. All other fields describe other people and
 * devices, so they tell browsers and password managers to leave them alone.
 * <p>
 * The tests look at every {@code input} and {@code textarea} of the page, those in shadow roots included.
 */
class PasswordManagerBrowserTest extends BrowserTest {

    /** Inputs that lack a mark, each with the field it belongs to and what it has. */
    private static final String UNMARKED = "return deepAll(document, 'input, textarea').filter(i => !("
            + "(i.getAttribute('autocomplete') === 'new-password'"
            + "   || i.type !== 'password' && i.getAttribute('autocomplete') === 'off')"
            + " && i.getAttribute('name') === 'findanything'"
            + " && i.hasAttribute('data-bwignore') && i.hasAttribute('data-1p-ignore')"
            + " && i.getAttribute('data-lpignore') === 'true' && i.getAttribute('data-form-type') === 'other'))"
            + ".map(i => { const host = i.getRootNode().host;"
            + " return (host ? host.localName + ' ' + (host.label || host.placeholder || host.id) : 'document')"
            + " + ': ' + i.outerHTML; })";

    @BeforeEach
    void insertRows() {
        insertOneRowEverywhere();
        insertAuthenticationAttribute("Secret-Word", "", true);
        insertAuthorizationAttribute("Secret-Word", "", true);
    }

    @ParameterizedTest
    @EnumSource(Screen.class)
    void fieldsOfAScreenAreNotFilled(Screen screen) {
        openAsAdmin(screen);
        screen.sections().forEach(this::section);

        expectAllMarked();
    }

    @Test
    void fieldsOfCreateEditAndDeleteDialogsAreNotFilled() {
        for (Screen screen : new Screen[]{Screen.NAS, Screen.NAS_GROUPS, Screen.USERS, Screen.USER_GROUPS,
                Screen.ATTRIBUTES, Screen.SYSTEM_USERS}) {
            for (String heading : screen.sections()) {
                for (String button : new String[]{"Create", "Edit", "Delete"}) {
                    openDialog(screen, heading, button);

                    expectAllMarked();
                }
            }
        }
    }

    @Test
    void fieldsOfTheOtherDialogsAreNotFilled() {
        openDialog(Screen.USER_TO_GROUP, null, "Add user to group");
        expectAllMarked();
        openDialog(Screen.USER_TO_GROUP, null, "Remove user from group");
        expectAllMarked();
        openDialog(Screen.ACCOUNTING, null, "Set Acct Stop Time");
        expectAllMarked();
        for (String heading : Screen.AUTH.sections()) {
            openDialog(Screen.AUTH, heading, "Delete");
            expectAllMarked();
            openDialog(Screen.AUTH, heading, "Clear attribute");
            expectAllMarked();
        }
    }

    @Test
    void fieldsThatAreSwappedInTheAssignDialogsAreNotFilled() {
        for (String heading : Screen.AUTH.sections()) {
            openAsAdmin(Screen.AUTH);
            section(heading).click("Assign attribute");
            Dialog assign = dialog("Assign " + heading.toLowerCase() + " attribute");
            expectAllMarked();

            assign.choose("Type", "group");
            browser.eventually(() -> assertThat(assign.labels()).contains("Group name"));
            assign.choose("Attribute", "Secret-Word");
            browser.eventually(() -> assertThat(assign.isMasked("Value")).isTrue());
            expectAllMarked();

            revealPasswords();
            browser.eventually(() -> assertThat(assign.isMasked("Value")).isFalse());
            expectAllMarked();
        }
    }

    @Test
    void fieldsOfTheNasWizardAreNotFilled() {
        openAsAdmin(Screen.NAS);
        Dialog step = openWizardFor("NAS", "Create NAS");
        expectAllMarked();
        step.type("Name", "10.0.0.2");
        step.type("Secret", "s3cret");
        step.click("Next");
        Dialog group = dialog("Add NAS to group?");
        group.chooseRadioButton("Existing group");
        expectAllMarked();
        group.chooseRadioButton("New group");
        expectAllMarked();
    }

    @Test
    void fieldsOfTheNasGroupWizardAreNotFilled() {
        openAsAdmin(Screen.NAS);
        openWizardFor("NAS group", "Create NAS group");

        expectAllMarked();
    }

    @Test
    void fieldsOfTheUserWizardAreNotFilled() {
        openAsAdmin(Screen.USERS);
        Dialog step = openWizardFor("User", "Create Radius user");
        expectAllMarked();
        step.type("Username", "john");
        step.click("Next");
        Dialog groups = dialog("User's groups");
        groups.click("Add user to group");
        dialog("Add user to group").openOptions("Group name");
        expectAllMarked();
        dialog("Add user to group").pickOption("Group name", "staff");
        dialog("Add user to group").finish("Cancel");
        groups.click("Create group");
        dialog("Create Radius group");
        expectAllMarked();
        dialog("Create Radius group").finish("Cancel");
        groups.click("Next");
        dialog("Attributes");
        for (String heading : new String[]{"Authentication", "Authorization"}) {
            section(heading).click("Add");
            Dialog assign = dialog("Assign " + heading.toLowerCase() + " attribute");
            expectAllMarked();
            assign.choose("Attribute", "Secret-Word");
            browser.eventually(() -> assertThat(assign.isMasked("Value")).isTrue());
            expectAllMarked();
            assign.finish("Cancel");
        }
    }

    @Test
    void fieldsOfTheUserGroupWizardAreNotFilled() {
        openAsAdmin(Screen.USER_GROUPS);
        Dialog step = openWizardFor("User group", "Create Radius group");
        expectAllMarked();
        step.type("Name", "visitors");
        step.click("Next");
        dialog("Users in group").click("Add user to group");
        dialog("Add user to group");
        expectAllMarked();
    }

    @Test
    void fieldsOfTheAttributeWizardAreNotFilled() {
        openAsAdmin(Screen.ATTRIBUTES);
        Dialog step = openWizardFor("Attribute", "New attribute");
        expectAllMarked();
        step.choose("Type", "Authentication attribute");
        step.type("Name", "Another-Secret");
        step.setCheckbox("Sensitive", true);
        step.click("Next");
        Dialog user = dialog("Add to user");
        expectAllMarked();
        user.click("Next");
        dialog("Add to group");
        expectAllMarked();
    }

    /**
     * Also what no screen has today: a field in a new shadow root, and a Vaadin field whose properties change, which
     * makes Vaadin set or remove the attributes of its input again.
     */
    @Test
    void fieldsAddedLaterAreNotFilled() {
        openAsAdmin(Screen.NAS);
        browser.js("const div = document.body.appendChild(document.createElement('div'));"
                + "div.attachShadow({mode: 'open'}).innerHTML = '<input><textarea></textarea>';"
                + "const added = document.createElement('vaadin-password-field');"
                + "added.id = 'later'; document.body.appendChild(added)");
        expectAllMarked();

        browser.js("const added = document.getElementById('later');"
                + "added.placeholder = 'a'; added.placeholder = ''; added.autocomplete = 'off'");

        expectAllMarked();
    }

    @Test
    void inputThatAsksLaterLosesAllMarks() {
        openAsAdmin(Screen.NAS);
        browser.js("document.body.appendChild(document.createElement('input')).id = 'later'");
        expectAllMarked();

        browser.js("document.getElementById('later').setAttribute('autocomplete', 'username')");

        browser.eventually(() -> assertThat(browser.<String>js("return [...document.getElementById('later').attributes]"
                + ".map(a => a.name).sort().join()")).isEqualTo("autocomplete,id"));
    }

    @Test
    void loginFormAsksForTheCredentials() {
        openAsVisitor("login");

        String inputs = "return deepAll(document, 'input, textarea').map(i => [i.type, i.getAttribute('name'),"
                + " i.getAttribute('autocomplete'), ['data-bwignore', 'data-1p-ignore', 'data-lpignore',"
                + " 'data-form-type'].filter(a => i.hasAttribute(a)).join()].join(' '))";
        browser.eventually(() -> assertThat(browser.<List<String>>js(inputs))
                .containsExactly("text username username ", "password password current-password "));
        revealPasswords();
        browser.eventually(() -> assertThat(browser.<List<String>>js(inputs))
                .containsExactly("text username username ", "text password current-password "));
    }

    private void openDialog(Screen screen, String heading, String button) {
        openAsAdmin(screen);
        if (!button.equals("Create")) {
            section(heading).selectRow(0);
        }
        section(heading).click(button);
        browser.eventually(() -> assertThat(openDialogs()).as("dialogs after '%s'", button).isEqualTo(1));
        browser.settle();
    }

    private void revealPasswords() {
        browser.js("deepAll(document, 'vaadin-password-field').forEach(f => f._togglePasswordVisibility())");
    }

    private void expectAllMarked() {
        browser.eventually(() -> {
            assertThat(browser.<List<String>>js("return deepAll(document, 'input, textarea')")).isNotEmpty();
            assertThat(browser.<List<String>>js(UNMARKED)).as("inputs without marks").isEmpty();
        });
    }

}
