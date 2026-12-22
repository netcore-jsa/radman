package software.netcore.radman.browser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.jdbc.core.JdbcTemplate;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The "Add" wizard: what is the same for all of its paths. The paths themselves are in {@link WizardPathsBrowserTest}.
 */
class WizardBrowserTest extends BrowserTest {

    /** A path with an input for each step, which uses all optional parts. */
    enum Path {

        NAS("NAS",
                step("Create NAS", wizard -> {
                    wizard.type("Name", "10.0.0.1");
                    wizard.type("Short name", "core");
                    wizard.type("Server", "virtual1");
                    wizard.type("Port", "1812");
                    wizard.type("Secret", "s3cret");
                    wizard.type("Type", "cisco");
                    wizard.type("Community", "public");
                    wizard.type("Description", "main hall");
                }),
                step("Add NAS to group?", wizard -> {
                    wizard.chooseRadioButton("Existing group");
                    wizard.choose("Group name", "switches");
                })),
        NAS_GROUP("NAS group",
                step("Create NAS group", wizard -> {
                    wizard.type("Group name", "routers");
                    wizard.section().selectRow(1);
                })),
        USER("User",
                step("Create Radius user", wizard -> {
                    wizard.type("Username", "john");
                    wizard.type("Description", "a guest");
                }),
                step("User's groups", wizard -> {
                    wizard.click("Add user to group");
                    Dialog add = wizard.dialogOnTop("Add user to group");
                    add.choose("Group name", "staff");
                    add.finish("Add");
                    wizard.click("Create group");
                    Dialog create = wizard.dialogOnTop("Create Radius group");
                    create.type("Name", "visitors");
                    create.finish("Create");
                }),
                step("Attributes", wizard -> {
                    wizard.section("Authentication").click("Add");
                    assign(wizard.dialogOnTop("Assign authentication attribute"), "Attribute", "Cleartext-Password");
                    wizard.section("Authorization").click("Add");
                    assign(wizard.dialogOnTop("Assign authorization attribute"), "Attribute", "Reply-Message");
                })),
        USER_GROUP("User group",
                step("Create Radius group", wizard -> {
                    wizard.type("Name", "visitors");
                    wizard.type("Description", "new ones");
                }),
                step("Users in group", wizard -> {
                    wizard.click("Add user to group");
                    Dialog add = wizard.dialogOnTop("Add user to group");
                    add.choose("Username", "alice");
                    add.finish("Add");
                })),
        ATTRIBUTE("Attribute",
                step("New attribute", wizard -> {
                    wizard.choose("Type", "Authentication attribute");
                    wizard.type("Name", "NT-Password");
                    wizard.type("Description", "a hash");
                    wizard.setCheckbox("Sensitive", true);
                }),
                step("Add to user", wizard -> fillAssignment(wizard, "Username", "alice")),
                step("Add to group", wizard -> fillAssignment(wizard, "Group name", "staff")));

        final String type;
        final List<Step> steps;

        Path(String type, Step... steps) {
            this.type = type;
            this.steps = asList(steps);
        }

        private static Step step(String title, Consumer<Dialog> input) {
            return new Step(title, input);
        }

        private static void assign(Dialog dialog, String label, String choice) {
            fillAssignment(dialog, label, choice);
            dialog.finish("Assign");
        }

        private static void fillAssignment(Dialog dialog, String label, String choice) {
            dialog.choose(label, choice);
            dialog.choose("Operation", ":=");
            dialog.type("Value", "s3cret");
        }

    }

    static class Step {

        final String title;
        final Consumer<Dialog> input;

        Step(String title, Consumer<Dialog> input) {
            this.title = title;
            this.input = input;
        }

    }

    @BeforeEach
    void insertKnownEntities() {
        insertUser("alice", "first");
        insertGroup("staff", "everybody");
        insertAuthenticationAttribute("Cleartext-Password", "password", false);
        insertAuthorizationAttribute("Reply-Message", "greeting", false);
        insertNas("10.0.0.8", "one", "x");
        insertNas("10.0.0.9", "two", "x");
        insertNasGroup("switches", "10.0.0.8", null);
    }

    // --- choice of the type

    @Test
    void aTypeHasToBeChosenFirst() {
        openAsAdmin(Screen.NAS);
        Dialog wizard = openWizard();
        assertThat(wizard.radioButtons()).containsExactly("NAS", "NAS group", "User", "User group", "Attribute");
        assertThat(wizard.chosenRadioButtons()).isEmpty();
        assertThat(wizard.buttons()).containsExactly("Cancel", "Previous", "Next");
        assertThat(wizard.isEnabled("Previous")).isFalse();
        assertThat(wizard.errors()).isEmpty();

        wizard.click("Next");

        wizard.expectErrors("Type: Type is required");
        wizard.chooseRadioButton("User");
        wizard.expectErrors();
        wizard.click("Next");
        assertThat(dialog("Create Radius user").isEnabled("Previous")).isTrue();
    }

    @Test
    void onlyOneWizardOpensAtATime() {
        openAsAdmin(Screen.NAS);

        browser.js("const add = deepAll(document, '#page-nav-links vaadin-button').find(b => text(b) === 'Add');"
                + "add.click(); add.click()");
        dialog("Add");
        browser.settle();

        assertThat(openDialogs()).isEqualTo(1);
    }

    // --- going back and forth

    /**
     * Goes back to the beginning after each step was filled in, and forward again.
     */
    @ParameterizedTest
    @EnumSource(Path.class)
    void goingBackKeepsTheInput(Path path) {
        openAsAdmin(Screen.NAS);
        Dialog wizard = openWizardFor(path.type, path.steps.get(0).title);
        List<String> inputs = new ArrayList<>();
        for (int i = 0; i < path.steps.size(); i++) {
            wizard = dialog(path.steps.get(i).title);
            path.steps.get(i).input.accept(wizard);
            inputs.add(wizard.state());
            if (i < path.steps.size() - 1) {
                wizard.click("Next");
            }
        }

        for (int i = path.steps.size() - 1; i >= 0; i--) {
            wizard = dialog(path.steps.get(i).title);
            expectState(wizard, inputs.get(i));
            wizard.click("Previous");
        }
        assertThat(dialog("Add").chosenRadioButtons()).containsExactly(path.type);
        dialog("Add").click("Next");
        for (int i = 0; i < path.steps.size(); i++) {
            wizard = dialog(path.steps.get(i).title);
            expectState(wizard, inputs.get(i));
            wizard.click(i < path.steps.size() - 1 ? "Next" : "Finish");
        }

        wizard.expectClosed();
        assertThat(rowsOf(path)).isEqualTo(expectedRowsOf(path));
    }

    private void expectState(Dialog wizard, String state) {
        browser.eventually(() -> assertThat(wizard.state()).isEqualTo(state));
    }

    private List<String> rowsOf(Path path) {
        switch (path) {
            case NAS:
                List<String> rows = query(radius, "SELECT * FROM nas WHERE nasname = '10.0.0.1'");
                assertThat(rows).hasSize(1);
                assertThat(rows.get(0)).contains("core", "cisco", "1812", "s3cret", "virtual1", "public", "main hall");
                return query(radius, "SELECT groupname, nasipaddress FROM radhuntgroup ORDER BY id");
            case NAS_GROUP:
                return query(radius, "SELECT groupname, nasipaddress FROM radhuntgroup ORDER BY id");
            case USER:
                List<String> user = query(radman, "SELECT username, description FROM radius_user ORDER BY id");
                user.addAll(query(radman, "SELECT name FROM radius_group ORDER BY id"));
                user.addAll(membershipRows());
                user.addAll(attributeRows("radcheck"));
                user.addAll(attributeRows("radreply"));
                return user;
            case USER_GROUP:
                List<String> group = query(radman, "SELECT name, description FROM radius_group ORDER BY id");
                group.addAll(membershipRows());
                return group;
            default:
                List<String> attribute = query(radman,
                        "SELECT name, description, sensitive_data FROM radcheck_attribute ORDER BY id");
                attribute.addAll(attributeRows("radcheck"));
                attribute.addAll(attributeRows("radgroupcheck"));
                return attribute;
        }
    }

    private static List<String> expectedRowsOf(Path path) {
        switch (path) {
            case NAS:
                return asList("switches | 10.0.0.8", "switches | 10.0.0.1");
            case NAS_GROUP:
                return asList("switches | 10.0.0.8", "routers | 10.0.0.9");
            case USER:
                return asList("alice | first", "john | a guest", "staff", "visitors", "john staff", "john visitors",
                        "john Cleartext-Password := s3cret", "john Reply-Message := s3cret");
            case USER_GROUP:
                return asList("staff | everybody", "visitors | new ones", "alice visitors");
            default:
                return asList("Cleartext-Password | password | false", "NT-Password | a hash | true",
                        "alice NT-Password := s3cret", "staff NT-Password := s3cret");
        }
    }

    @Test
    void laterStepsUseTheCorrectedName() {
        insertRadUserGroup("jane", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        Dialog user = openWizardFor("User", "Create Radius user");
        user.type("Username", "john");
        user.click("Next");
        Path.USER.steps.get(1).input.accept(dialog("User's groups"));
        dialog("User's groups").click("Next");
        Path.USER.steps.get(2).input.accept(dialog("Attributes"));
        dialog("Attributes").click("Previous");
        dialog("User's groups").click("Previous");

        // jane is in the group already, which only shows at the end
        user.type("Username", "jane");
        user.click("Next");
        dialog("User's groups").click("Next");
        dialog("Attributes").click("Finish");
        browser.eventually(() -> assertThat(dialog("Attributes").text()).contains("User already in the group"));
        assertThat(query(radman, "SELECT username FROM radius_user")).containsExactly("alice");
        assertThat(membershipRows()).containsExactly("jane staff");

        dialog("Attributes").click("Previous");
        dialog("User's groups").click("Previous");
        user.type("Username", "jill");
        user.click("Next");
        dialog("User's groups").click("Next");
        assertThat(dialog("Attributes").text()).doesNotContain("User already in the group");
        dialog("Attributes").finish("Finish");

        assertThat(membershipRows()).containsExactly("jane staff", "jill staff", "jill visitors");
        assertThat(attributeRows("radcheck")).containsExactly("jill Cleartext-Password := s3cret");
        assertThat(query(radman, "SELECT username FROM radius_user ORDER BY id")).containsExactly("alice", "jill");
    }

    @Test
    void choosingAnotherTypeDropsTheInput() {
        openAsAdmin(Screen.USERS);
        Dialog user = openWizardFor("User", "Create Radius user");
        user.type("Username", "john");
        user.click("Next");
        Path.USER.steps.get(1).input.accept(dialog("User's groups"));
        dialog("User's groups").click("Previous");
        user.click("Previous");

        Dialog type = dialog("Add");
        type.chooseRadioButton("User group");
        type.click("Next");
        assertThat(dialog("Create Radius group").value("Name")).isEmpty();
        dialog("Create Radius group").type("Name", "others");
        dialog("Create Radius group").click("Previous");
        type.chooseRadioButton("User");
        type.click("Next");
        assertThat(user.value("Username")).isEmpty();
        user.type("Username", "jane");
        user.click("Next");
        assertThat(section("User's groups").rows()).isEmpty();
        dialog("User's groups").click("Next");
        dialog("Attributes").finish("Finish");

        section().expectColumn("Username", "alice", "jane");
        assertThat(query(radman, "SELECT name FROM radius_group")).containsExactly("staff");
        assertThat(membershipRows()).isEmpty();
    }

    // --- cancel

    /**
     * Cancels at each step, with the input of that step and all before it.
     */
    @ParameterizedTest
    @EnumSource(Path.class)
    void cancelAtAnyStepSavesNothing(Path path) {
        List<String> before = everything();
        openAsAdmin(Screen.NAS);
        openWizard().finish("Cancel");

        for (int last = 0; last < path.steps.size(); last++) {
            openWizardFor(path.type, path.steps.get(0).title);
            for (int i = 0; i <= last; i++) {
                Dialog wizard = dialog(path.steps.get(i).title);
                path.steps.get(i).input.accept(wizard);
                if (i < last) {
                    wizard.click("Next");
                } else {
                    wizard.finish("Cancel");
                }
            }
            assertThat(openDialogs()).isZero();
            assertThat(everything()).as("rows after cancelling step %s", last + 1).isEqualTo(before);
        }

        assertThat(openWizard().chosenRadioButtons()).isEmpty();
    }

    @Test
    void escapeClosesOnlyTheDialogOnTop() {
        openAsAdmin(Screen.NAS);
        Dialog user = openWizardFor("User", "Create Radius user");
        user.type("Username", "john");
        user.click("Next");
        dialog("User's groups").click("Create group");
        Dialog create = dialog("Create Radius group");
        create.type("Name", "visitors");

        create.pressEscape("Name");

        create.expectClosed();
        assertThat(dialog("User's groups").isOpen()).isTrue();
        assertThat(section("User's groups").rows()).isEmpty();
    }

    // --- finish

    /**
     * These two steps have the same size, so after the first click "Finish" is where "Next" was. The second click must
     * not press it.
     */
    @Test
    void doubleClickOnNextGoesOneStepOnly() {
        openAsAdmin(Screen.NAS);
        Path.ATTRIBUTE.steps.get(0).input.accept(openWizardFor("Attribute", "New attribute"));
        dialog("New attribute").click("Next");

        dialog("Add to user").doubleClick("Next");

        Dialog group = dialog("Add to group");
        browser.settle();
        assertThat(group.isOpen()).isTrue();
        assertThat(query(radman, "SELECT name FROM radcheck_attribute")).containsExactly("Cleartext-Password");
    }

    /**
     * Two clicks that the browser sends together, as it does while the server is busy.
     */
    @Test
    void twoQueuedClicksOnNextGoOneStepOnly() {
        openAsAdmin(Screen.NAS);
        Dialog wizard = openWizardFor("NAS", "Create NAS");
        wizard.type("Name", "10.0.0.1");
        wizard.type("Secret", "s3cret");

        wizard.clickTwiceAtOnce("Next");

        Dialog group = dialog("Add NAS to group?");
        browser.settle();
        assertThat(group.isOpen()).isTrue();
        assertThat(query(radius, "SELECT nasname FROM nas ORDER BY id")).containsExactly("10.0.0.8", "10.0.0.9");
    }

    @Test
    void finishSavesOnceHoweverOftenItIsClicked() {
        openAsAdmin(Screen.NAS_GROUPS);
        Dialog wizard = openWizardFor("NAS group", "Create NAS group");
        Path.NAS_GROUP.steps.get(0).input.accept(wizard);
        wizard.doubleClick("Finish");
        wizard.expectClosed();
        section().expectColumn("Group Name", "switches", "routers");

        wizard = openWizardFor("NAS group", "Create NAS group");
        Path.NAS_GROUP.steps.get(0).input.accept(wizard);
        wizard.type("Group name", "gateways");
        wizard.clickTwiceAtOnce("Finish");
        wizard.expectClosed();

        section().expectColumn("Group Name", "switches", "routers", "gateways");
        assertThat(query(radius, "SELECT groupname FROM radhuntgroup ORDER BY id"))
                .containsExactly("switches", "routers", "gateways");
    }

    /**
     * No field limits the length of a value, so the Radius database refuses it, after the user was created.
     */
    @Test
    void failedSaveIsShownAndKeepsTheInput() {
        List<String> before = everything();
        openAsAdmin(Screen.USERS);
        Dialog user = openWizardFor("User", "Create Radius user");
        Path.USER.steps.get(0).input.accept(user);
        user.click("Next");
        Path.USER.steps.get(1).input.accept(dialog("User's groups"));
        dialog("User's groups").click("Next");
        Dialog attributes = dialog("Attributes");
        section("Authentication").click("Add");
        Dialog assign = dialog("Assign authentication attribute");
        assign.choose("Attribute", "Cleartext-Password");
        assign.choose("Operation", ":=");
        assign.type("Value", repeat('x', 254));
        assign.finish("Assign");

        attributes.click("Finish");

        browser.eventually(() -> assertThat(attributes.text())
                .contains("Ooops, something went wrong, try again please"));
        assertThat(everything()).isEqualTo(before);
        section("Authentication").select("Attribute", "Cleartext-Password");
        section("Authentication").click("Delete");
        dialog("Remove from the wizard").finish("Remove");
        attributes.finish("Finish");
        section().expectColumn("Username", "alice", "john");
        assertThat(membershipRows()).containsExactly("john staff", "john visitors");
        assertThat(attributeRows("radcheck")).isEmpty();
    }

    /** The step for the NAS group offers the existing groups, so it needs the Radius database before it is shown. */
    @Test
    void failureToLoadTheNasGroupsIsShownAndKeepsTheInput() {
        openAsAdmin(Screen.USERS);
        Dialog type = openWizard();
        type.chooseRadioButton("User");

        radius.execute("ALTER TABLE radhuntgroup RENAME TO hidden_table");
        Dialog nas;
        try {
            type.chooseRadioButton("NAS");
            type.click("Next");
            nas = dialog("Create NAS");
            nas.type("Name", "10.0.0.1");
            nas.type("Secret", "s3cret");
            nas.click("Next");
            browser.eventually(() -> assertThat(dialog("Create NAS").text())
                    .contains("Ooops, something went wrong, try again please"));
        } finally {
            radius.execute("ALTER TABLE hidden_table RENAME TO radhuntgroup");
        }

        nas.click("Next");
        Dialog toGroup = dialog("Add NAS to group?");
        toGroup.chooseRadioButton("Existing group");
        toGroup.choose("Group name", "switches");
        toGroup.finish("Finish");
        assertThat(query(radius, "SELECT groupname FROM radhuntgroup WHERE nasipaddress = '10.0.0.1'"))
                .containsExactly("switches");
    }

    @Test
    void nameThatIsTakenInTheMeantimeLeadsBackToItsStep() {
        openAsAdmin(Screen.USERS);
        Dialog user = openWizardFor("User", "Create Radius user");
        user.type("Username", "john");
        user.click("Next");
        Path.USER.steps.get(1).input.accept(dialog("User's groups"));
        dialog("User's groups").click("Next");
        insertUser("john", "by somebody else");

        dialog("Attributes").click("Finish");

        dialog("Create Radius user").expectErrors("Username: User with the same username already exist.");
        assertThat(membershipRows()).isEmpty();
        user.type("Username", "jane");
        user.click("Next");
        section("User's groups").expectColumn("Group Name", "staff", "visitors");
        dialog("User's groups").click("Next");
        dialog("Attributes").finish("Finish");
        assertThat(membershipRows()).containsExactly("jane staff", "jane visitors");
    }

    /**
     * The step of the attributes has no field for this error, so it is above the buttons.
     */
    @Test
    void valueThatAppearsInRadiusInTheMeantimeIsNotReplaced() {
        openAsAdmin(Screen.USERS);
        Dialog user = openWizardFor("User", "Create Radius user");
        user.type("Username", "john");
        user.click("Next");
        dialog("User's groups").click("Next");
        Dialog attributes = dialog("Attributes");
        Path.USER.steps.get(2).input.accept(attributes);
        insertRadCheck("john", "Cleartext-Password", ":=", "old");
        List<String> before = everything();

        attributes.click("Finish");

        browser.eventually(() -> assertThat(attributes.text()).contains("User john already has a value for"
                + " Cleartext-Password in Radius. Finish without it, then change it on the Auth (AA) page."));
        assertThat(everything()).isEqualTo(before);
    }

    /**
     * A new attribute is a new column of this page, which refreshing the grid would not add.
     */
    @Test
    void pageBehindShowsNewColumnsToo() {
        openAsAdmin(Screen.AUTH);
        assertThat(section("Authentication").columns()).containsExactly("name", "type", "Cleartext-Password");
        Dialog wizard = openWizardFor("Attribute", "New attribute");
        wizard.choose("Type", "Authentication attribute");
        wizard.type("Name", "NT-Password");
        wizard.click("Next");
        dialog("Add to user").click("Next");
        dialog("Add to group").finish("Finish");

        browser.eventually(() -> assertThat(section("Authentication").columns())
                .containsExactly("name", "type", "Cleartext-Password", "NT-Password"));
        assertThat(browser.title()).isEqualTo(Screen.AUTH.title());
    }

    private List<String> everything() {
        List<String> rows = new ArrayList<>();
        for (String table : asList("radius_user", "radius_group", "radcheck_attribute", "radreply_attribute")) {
            rows.addAll(rowsOf(radman, table));
        }
        for (String table : asList("nas", "radhuntgroup", "radcheck", "radreply", "radgroupcheck", "radgroupreply",
                "radusergroup")) {
            rows.addAll(rowsOf(radius, table));
        }
        return rows;
    }

    private static List<String> rowsOf(JdbcTemplate database, String table) {
        return query(database, "SELECT * FROM " + table + " ORDER BY id");
    }

}
