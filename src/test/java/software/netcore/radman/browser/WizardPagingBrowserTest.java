package software.netcore.radman.browser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every list in the "Add" wizard with more entries than the 50 that are loaded at a time. {@link ComboBoxPagingBrowserTest}
 * does the same for the screens.
 */
class WizardPagingBrowserTest extends BrowserTest {

    private static final int ENTRIES = 123;

    @BeforeEach
    void insertEntries() {
        for (int i = 1; i <= ENTRIES; i++) {
            insertUser(entry("user", i), "");
            insertGroup(entry("group", i), "");
            insertAuthenticationAttribute(entry("check", i), "", false);
            insertAuthorizationAttribute(entry("reply", i), "", false);
            insertNas(entry("nas", i), "", "x");
            insertNasGroup(entry("hunt", i), entry("nas", i), null);
        }
    }

    private static String entry(String prefix, int number) {
        return String.format("%s%03d", prefix, number);
    }

    @Test
    void existingNasGroups() {
        openAsAdmin(Screen.NAS);
        Dialog nas = openWizardFor("NAS", "Create NAS");
        nas.type("Name", "new-nas");
        nas.type("Secret", "x");
        nas.click("Next");
        Dialog group = dialog("Add NAS to group?");
        group.chooseRadioButton("Existing group");
        chooseByScrolling(group, "Group name", "hunt");
        group.finish("Finish");

        assertThat(query(radius, "SELECT groupname FROM radhuntgroup WHERE nasipaddress = 'new-nas'"))
                .containsExactly("hunt123");
    }

    /**
     * Rows that are far apart are selected together, and stay selected while others are loaded.
     */
    @Test
    void nasesOfANasGroup() {
        openAsAdmin(Screen.NAS);
        Dialog wizard = openWizardFor("NAS group", "Create NAS group");
        wizard.type("Group name", "all");
        browser.eventually(() -> assertThat(wizard.section().size()).isEqualTo(ENTRIES));
        wizard.section().select("Nas Name", "nas002");
        wizard.section().scrollTo(ENTRIES - 1);
        wizard.section().select("Nas Name", "nas123");
        wizard.section().scrollTo(60);
        wizard.section().select("Nas Name", "nas061");
        wizard.finish("Finish");

        assertThat(query(radius, "SELECT nasipaddress FROM radhuntgroup WHERE groupname = 'all'"))
                .containsExactlyInAnyOrder("nas002", "nas061", "nas123");
    }

    /**
     * A row that was clicked is still selected after it was scrolled away, and a second click unselects it.
     */
    @Test
    void clickedRowsStaySelectedWhileScrolling() {
        openAsAdmin(Screen.NAS);
        Dialog wizard = openWizardFor("NAS group", "Create NAS group");
        wizard.type("Group name", "all");
        Section table = wizard.section();
        browser.eventually(() -> assertThat(table.size()).isEqualTo(ENTRIES));
        table.clickCell(0, 1);
        table.clickCell(1, 1);
        table.scrollTo(ENTRIES - 1);
        browser.eventually(() -> assertThat(table.column("Nas Name")).contains("nas123"));
        table.clickCell(table.column("Nas Name").indexOf("nas123"), 1);
        table.scrollTo(0);
        browser.eventually(() -> assertThat(table.selected("Nas Name")).containsExactly("nas001", "nas002"));
        table.clickCell(0, 1);
        browser.eventually(() -> assertThat(table.selected("Nas Name")).containsExactly("nas002"));
        wizard.finish("Finish");

        assertThat(query(radius, "SELECT nasipaddress FROM radhuntgroup WHERE groupname = 'all'"))
                .containsExactlyInAnyOrder("nas002", "nas123");
    }

    @Test
    void groupsAndAttributesOfAUser() {
        openAsAdmin(Screen.USERS);
        Dialog user = openWizardFor("User", "Create Radius user");
        user.type("Username", "john");
        user.click("Next");
        dialog("User's groups").click("Add user to group");
        chooseByScrolling(dialog("Add user to group"), "Group name", "group");
        dialog("Add user to group").finish("Add");
        dialog("User's groups").click("Next");
        section("Authentication").click("Add");
        assign("Assign authentication attribute", "check");
        section("Authorization").click("Add");
        assign("Assign authorization attribute", "reply");
        dialog("Attributes").finish("Finish");

        assertThat(membershipRows()).containsExactly("john group123");
        assertThat(attributeRows("radcheck")).containsExactly("john check123 := x");
        assertThat(attributeRows("radreply")).containsExactly("john reply123 := x");
    }

    private void assign(String title, String prefix) {
        Dialog assign = dialog(title);
        chooseByScrolling(assign, "Attribute", prefix);
        assign.choose("Operation", ":=");
        assign.type("Value", "x");
        assign.finish("Assign");
    }

    @Test
    void usersOfAUserGroup() {
        openAsAdmin(Screen.USER_GROUPS);
        Dialog group = openWizardFor("User group", "Create Radius group");
        group.type("Name", "staff");
        group.click("Next");
        dialog("Users in group").click("Add user to group");
        chooseByScrolling(dialog("Add user to group"), "Username", "user");
        dialog("Add user to group").finish("Add");
        dialog("Users in group").finish("Finish");

        assertThat(membershipRows()).containsExactly("user123 staff");
    }

    @Test
    void usersAndGroupsOfAnAttribute() {
        openAsAdmin(Screen.ATTRIBUTES);
        Dialog attribute = openWizardFor("Attribute", "New attribute");
        attribute.choose("Type", "Authorization attribute");
        attribute.type("Name", "Class");
        attribute.click("Next");
        Dialog user = dialog("Add to user");
        chooseByScrolling(user, "Username", "user");
        user.choose("Operation", ":=");
        user.type("Value", "x");
        user.click("Next");
        Dialog group = dialog("Add to group");
        chooseByScrolling(group, "Group name", "group");
        group.choose("Operation", ":=");
        group.type("Value", "x");
        group.finish("Finish");

        assertThat(attributeRows("radreply")).containsExactly("user123 Class := x");
        assertThat(attributeRows("radgroupreply")).containsExactly("group123 Class := x");
    }

    /**
     * Scrolls through the list and picks its last entry.
     */
    private void chooseByScrolling(Dialog dialog, String label, String prefix) {
        dialog.openOptions(label);
        assertThat(dialog.openOptions()).contains(entry(prefix, 1));
        for (int number : new int[]{45, 55, 100, ENTRIES}) {
            dialog.scrollOptionsTo(label, number - 1);
            browser.eventually(() -> assertThat(dialog.openOptions())
                    .contains(entry(prefix, number)).doesNotContain(""));
        }
        dialog.pickOption(label, entry(prefix, ENTRIES));
    }

}
