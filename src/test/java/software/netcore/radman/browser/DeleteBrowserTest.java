package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.openqa.selenium.Keys;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every delete action of the application asks for a confirmation. On every screen, a delete and a search also clear the
 * selection.
 * <p>
 * A new delete button goes into {@link #blocks()}, or into the test of its wizard path. The tests fail for a button
 * with the caption "Delete", "Remove..." or "Clear..." that is not listed there.
 */
class DeleteBrowserTest extends BrowserTest {

    private static final String REMOVAL = "Remove from the wizard";

    /** A table of the wizard, with the row that the test removes. */
    static class Table {

        private final String heading;
        private final String column;
        private final String removed;
        private final String kept;
        private final String removeButton;
        private final String question;

        Table(String heading, String column, String removed, String kept, String removeButton, String question) {
            this.heading = heading;
            this.column = column;
            this.removed = removed;
            this.kept = kept;
            this.removeButton = removeButton;
            this.question = question;
        }

    }

    static class Block {

        private final Screen screen;
        private final String heading;
        private final String deleteButton;
        private final String dialogTitle;
        private final String confirmButton;
        private final List<String> buttonsWithoutSelection;

        Block(Screen screen, String heading, String deleteButton, String dialogTitle, String confirmButton,
              String... buttonsWithoutSelection) {
            this.screen = screen;
            this.heading = heading;
            this.deleteButton = deleteButton;
            this.dialogTitle = dialogTitle;
            this.confirmButton = confirmButton;
            this.buttonsWithoutSelection = asList(buttonsWithoutSelection);
        }

        @Override
        public String toString() {
            return (heading == null ? screen.menuLabel() : heading) + ", " + deleteButton;
        }

    }

    static Stream<Block> blocks() {
        return Stream.of(
                new Block(Screen.USERS, null, "Delete", "Delete Radius user", "Delete",
                        "Create", "Load from Radius"),
                new Block(Screen.USER_GROUPS, null, "Delete", "Delete Radius group", "Delete",
                        "Create", "Load from Radius"),
                new Block(Screen.ATTRIBUTES, "Authentication attributes", "Delete", "Delete attribute", "Confirm",
                        "Create", "Load from Radius"),
                new Block(Screen.ATTRIBUTES, "Authorization attributes", "Delete", "Delete attribute", "Confirm",
                        "Create", "Load from Radius"),
                new Block(Screen.NAS, null, "Delete", "Delete NAS", "Delete", "Create"),
                new Block(Screen.NAS_GROUPS, null, "Delete", "Delete NAS group", "Delete", "Create"),
                new Block(Screen.AUTH, "Authentication", "Delete", "Delete assigned attributes", "Confirm",
                        "Assign attribute"),
                new Block(Screen.AUTH, "Authorization", "Delete", "Delete assigned attributes", "Confirm",
                        "Assign attribute"),
                // the only attribute of the row, so that clearing it takes the row away
                new Block(Screen.AUTH, "Authentication", "Clear attribute", "Clear attribute", "Clear",
                        "Assign attribute"),
                new Block(Screen.AUTH, "Authorization", "Clear attribute", "Clear attribute", "Clear",
                        "Assign attribute"),
                new Block(Screen.USER_TO_GROUP, null, "Remove user from group", "Delete User to Group mapping", "Delete",
                        "Add user to group"),
                new Block(Screen.SYSTEM_USERS, null, "Delete", "Delete system user", "Confirm", "Create"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blocks")
    void deleteAsksFirstAndOnlyConfirmingDeletes(Block block) {
        insertOneRowEverywhere();
        openAsAdmin(block.screen);
        Section section = section(block.heading);
        browser.eventually(() -> assertThat(section.rows()).isNotEmpty());
        List<List<String>> rows = section.rows();
        List<String> stored = stored();
        section.selectRow(rows.size() - 1);
        assertThat(section.enabledButtons()).contains(block.deleteButton);

        section.click(block.deleteButton);
        Dialog confirmation = dialog(block.dialogTitle);
        assertThat(confirmation.buttons()).containsExactly("Cancel", block.confirmButton);
        assertThat(section.rows()).isEqualTo(rows);
        assertThat(stored()).isEqualTo(stored);

        confirmation.finish("Cancel");
        assertThat(section.rows()).isEqualTo(rows);
        assertThat(stored()).isEqualTo(stored);
        assertThat(section.enabledButtons()).contains(block.deleteButton);

        section.click(block.deleteButton);
        dialog(block.dialogTitle).finish(block.confirmButton);

        browser.eventually(() -> assertThat(section.rows()).hasSize(rows.size() - 1));
        assertThat(stored()).isNotEqualTo(stored);
        assertThat(section.enabledButtons()).containsExactlyElementsOf(block.buttonsWithoutSelection);
    }

    @ParameterizedTest
    @EnumSource(Screen.class)
    void screenHasNoOtherDeleteButton(Screen screen) {
        insertOneRowEverywhere();
        openAsAdmin(screen);
        List<Block> listed = blocks().filter(block -> block.screen == screen).collect(Collectors.toList());
        for (String heading : screen.sections()) {
            Section section = section(heading);
            browser.eventually(() -> assertThat(section.rows()).isNotEmpty());
        }

        for (String heading : screen.sections()) {
            assertThat(deleteCaptions(section(heading).buttons())).containsExactlyInAnyOrderElementsOf(listed.stream()
                    .filter(block -> Objects.equals(block.heading, heading))
                    .map(block -> block.deleteButton)
                    .collect(Collectors.toList()));
        }
        assertThat(deleteCaptions(browser.js("return deepAll(document, 'vaadin-button').filter(shown).map(text)")))
                .hasSize(listed.size());
    }

    @Test
    void wizardAsksBeforeItRemovesAGroupOfTheUser() {
        insertOneRowEverywhere();
        insertGroup("guests", "");
        openAsAdmin(Screen.NAS);
        Dialog user = openWizardFor("User", "Create Radius user");
        expectRemovals(user);
        user.type("Username", "john");
        user.click("Next");

        Dialog groups = dialog("User's groups");
        addToGroup(groups, "Group name", "staff");
        addToGroup(groups, "Group name", "guests");
        expectRemovals(groups, new Table("User's groups", "Group Name", "staff", "guests",
                "Remove user from group", "Remove the group 'staff' from the wizard? Nothing is saved yet."));

        groups.click("Create group");
        Dialog create = dialog("Create Radius group");
        create.type("Name", "visitors");
        create.finish("Create");
        expectRemovals(groups, new Table("User's groups", "Group Name", "visitors", "guests",
                "Remove user from group", "Remove the new group 'visitors', which will then not be created, "
                + "from the wizard? Nothing is saved yet."));
    }

    @Test
    void wizardAsksBeforeItRemovesAnAttributeOfTheUser() {
        insertAuthenticationAttribute("Cleartext-Password", "", true);
        insertAuthenticationAttribute("Calling-Station-Id", "", false);
        insertAuthorizationAttribute("Reply-Message", "", false);
        insertAuthorizationAttribute("Framed-IP-Address", "", false);
        openAsAdmin(Screen.NAS);
        Dialog attributes = openAttributesOfNewUser();
        assertThat(attributes.buttons()).contains("Finish");
        assign("Authentication", "Cleartext-Password", "s3cret");
        assign("Authentication", "Calling-Station-Id", "station");
        assign("Authorization", "Reply-Message", "welcome");
        assign("Authorization", "Framed-IP-Address", "10.0.0.5");

        // the question names the attribute, never its value
        expectRemovals(attributes,
                new Table("Authentication", "Attribute", "Cleartext-Password", "Calling-Station-Id", "Delete",
                        "Remove the authentication attribute 'Cleartext-Password' from the wizard? "
                                + "Nothing is saved yet."),
                new Table("Authorization", "Attribute", "Reply-Message", "Framed-IP-Address", "Delete",
                        "Remove the authorization attribute 'Reply-Message' from the wizard? Nothing is saved yet."));
    }

    @Test
    void wizardAsksBeforeItRemovesAUserOfTheGroup() {
        insertUser("alice", "");
        insertUser("bob", "");
        openAsAdmin(Screen.NAS);
        Dialog group = openWizardFor("User group", "Create Radius group");
        expectRemovals(group);
        group.type("Name", "visitors");
        group.click("Next");

        Dialog users = dialog("Users in group");
        assertThat(users.buttons()).contains("Finish");
        addToGroup(users, "Username", "alice");
        addToGroup(users, "Username", "bob");

        expectRemovals(users, new Table("Users in group", "Username", "alice", "bob", "Remove user from group",
                "Remove the user 'alice' from the wizard? Nothing is saved yet."));
    }

    @Test
    void otherStepsOfTheWizardHaveNoDeleteButton() {
        insertOneRowEverywhere();
        openAsAdmin(Screen.NAS);
        Dialog types = openWizard();
        // each of these has a test of its steps
        assertThat(types.radioButtons()).containsExactly("NAS", "NAS group", "User", "User group", "Attribute");
        types.finish("Cancel");

        Dialog nas = openWizardFor("NAS", "Create NAS");
        expectRemovals(nas);
        nas.type("Name", "10.0.0.2");
        nas.type("Secret", "s3cret");
        nas.click("Next");
        expectRemovals(dialog("Add NAS to group?"));
        assertThat(dialog("Add NAS to group?").buttons()).contains("Finish");
        dialog("Add NAS to group?").finish("Cancel");

        Dialog nasGroup = openWizardFor("NAS group", "Create NAS group");
        expectRemovals(nasGroup);
        assertThat(nasGroup.buttons()).contains("Finish");
        nasGroup.finish("Cancel");

        Dialog attribute = openWizardFor("Attribute", "New attribute");
        expectRemovals(attribute);
        attribute.choose("Type", "Authentication attribute");
        attribute.type("Name", "Calling-Station-Id");
        attribute.click("Next");
        expectRemovals(dialog("Add to user"));
        dialog("Add to user").click("Next");
        expectRemovals(dialog("Add to group"));
        assertThat(dialog("Add to group").buttons()).contains("Finish");
    }

    @Test
    void escapeAndAClickOutsideCloseTheQuestionButNotTheWizard() {
        insertAuthenticationAttribute("Cleartext-Password", "", false);
        openAsAdmin(Screen.NAS);
        Dialog attributes = openAttributesOfNewUser();
        assign("Authentication", "Cleartext-Password", "s3cret");
        section("Authentication").selectRow(0);
        String entered = attributes.state();

        section("Authentication").click("Delete");
        Dialog confirmation = dialog(REMOVAL);
        browser.type("return dialog(arguments[0])", Keys.ESCAPE, REMOVAL);
        confirmation.expectClosed();
        assertThat(attributes.isOpen()).isTrue();
        assertThat(attributes.state()).isEqualTo(entered);

        section("Authentication").click("Delete");
        confirmation = dialog(REMOVAL);
        browser.js("document.body.click()");
        browser.settle();
        confirmation.expectClosed();
        assertThat(attributes.isOpen()).isTrue();
        assertThat(attributes.state()).isEqualTo(entered);
    }

    /**
     * The question opens in the middle of the screen, so the second click of a double click on a button of a table can
     * hit its confirm button.
     */
    @Test
    void secondClickOfADoubleClickDoesNotConfirmTheRemoval() {
        insertAuthenticationAttribute("Cleartext-Password", "", false);
        openAsAdmin(Screen.NAS);
        openAttributesOfNewUser();
        assign("Authentication", "Cleartext-Password", "s3cret");
        section("Authentication").selectRow(0);
        section("Authentication").click("Delete");
        dialog(REMOVAL);

        browser.js("button(dialog(arguments[0]), 'Remove')"
                + ".dispatchEvent(new MouseEvent('click', {bubbles: true, composed: true, detail: 2}))", REMOVAL);
        browser.settle();

        assertThat(dialog(REMOVAL).isOpen()).isTrue();
        assertThat(section("Authentication").column("Attribute")).containsExactly("Cleartext-Password");
    }

    /**
     * Checks that the step has a delete button for each of the tables and no other one, and that each asks first.
     */
    private void expectRemovals(Dialog step, Table... tables) {
        assertThat(deleteCaptions(step.buttons()))
                .containsExactlyElementsOf(Stream.of(tables).map(table -> table.removeButton)
                        .collect(Collectors.toList()));
        for (Table table : tables) {
            Section section = section(table.heading);
            section.select(table.column, table.removed);
            String entered = step.state();
            List<String> stored = stored();

            section.click(table.removeButton);
            Dialog confirmation = dialog(REMOVAL);
            assertThat(openDialogs()).isEqualTo(2);
            assertThat(confirmation.buttons()).containsExactly("Cancel", "Remove");
            assertThat(confirmation.text()).contains(table.question).doesNotContain("s3cret");
            assertThat(step.state()).isEqualTo(entered);

            confirmation.finish("Cancel");
            assertThat(step.state()).isEqualTo(entered);

            section.click(table.removeButton);
            dialog(REMOVAL).finish("Remove");
            section.expectColumn(table.column, table.kept);
            assertThat(section.isEnabled(table.removeButton)).isFalse();
            assertThat(step.isOpen()).isTrue();
            assertThat(stored()).isEqualTo(stored);
        }
    }

    private static List<String> deleteCaptions(List<String> captions) {
        return captions.stream().filter(caption -> caption.matches("(Delete|Remove|Clear)\\b.*"))
                .collect(Collectors.toList());
    }

    private Dialog openAttributesOfNewUser() {
        Dialog user = openWizardFor("User", "Create Radius user");
        user.type("Username", "john");
        user.click("Next");
        dialog("User's groups").click("Next");
        return dialog("Attributes");
    }

    private void addToGroup(Dialog step, String label, String name) {
        step.click("Add user to group");
        Dialog add = dialog("Add user to group");
        add.choose(label, name);
        add.finish("Add");
    }

    private void assign(String heading, String attribute, String value) {
        section(heading).click("Add");
        Dialog assign = dialog("Assign " + heading.toLowerCase() + " attribute");
        assign.choose("Attribute", attribute);
        assign.choose("Operation", ":=");
        assign.type("Value", value);
        assign.finish("Assign");
    }

    /**
     * Number of rows of every table of both databases.
     */
    private List<String> stored() {
        List<String> counts = new ArrayList<>();
        Stream.of("system_user", "radius_user", "radius_group", "radcheck_attribute", "radreply_attribute")
                .forEach(table -> counts.addAll(query(radman, "SELECT COUNT(*) FROM " + table)));
        Stream.of("nas", "radhuntgroup", "radcheck", "radreply", "radgroupcheck", "radgroupreply", "radusergroup",
                "radacct").forEach(table -> counts.addAll(query(radius, "SELECT COUNT(*) FROM " + table)));
        return counts;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blocks")
    void rowThatTheSearchHidesIsNoLongerSelected(Block block) {
        insertOneRowEverywhere();
        openAsAdmin(block.screen);
        Section section = section(block.heading);
        browser.eventually(() -> assertThat(section.rows()).isNotEmpty());
        section.selectRow(0);
        assertThat(section.enabledButtons()).contains(block.deleteButton);

        section.search("nothing has this name");

        browser.eventually(() -> assertThat(section.rows()).isEmpty());
        assertThat(section.enabledButtons()).containsExactlyElementsOf(block.buttonsWithoutSelection);
    }

}
