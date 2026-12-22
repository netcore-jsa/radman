package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Saving a record that somebody else deleted while the edit dialog was open.
 */
class DeletedRecordBrowserTest extends BrowserTest {

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "USERS,,Username,alice,bob,Edit Radius user,radius_user,username",
            "USER_GROUPS,,Name,staff,guests,Edit Radius group,radius_group,name",
            "ATTRIBUTES,Authentication attributes,Name,First,Second,Edit authentication attribute,radcheck_attribute,name",
            "ATTRIBUTES,Authorization attributes,Name,First,Second,Edit authorization attribute,radreply_attribute,name",
            "SYSTEM_USERS,,Username,reader,admin,Edit system user,system_user,username",
            "NAS,,Nas Name,10.0.0.1,10.0.0.2,Edit NAS,nas,nasname",
            "NAS_GROUPS,,Group Name,routers,switches,Edit NAS group,radhuntgroup,groupname"})
    void saveIsRefused(Screen screen, String heading, String column, String deleted, String kept, String title,
                       String table, String nameColumn) {
        insertTwoRowsEverywhere();
        openAsAdmin(screen);
        Section section = section(heading);
        section.select(column, deleted);
        section.click("Edit");
        Dialog edit = dialog(title);
        boolean inRadius = screen == Screen.NAS || screen == Screen.NAS_GROUPS;
        (inRadius ? radius : radman).update("DELETE FROM " + table + " WHERE " + nameColumn + " = ?", deleted);

        edit.finish("Save");

        expectRefusal(section, column, kept);
        assertThat(query(inRadius ? radius : radman, "SELECT " + nameColumn + " FROM " + table
                + " WHERE " + nameColumn + " = ?", deleted)).isEmpty();
    }

    @Test
    void confirmedChangeOfADeletedNasIsRefused() {
        insertTwoRowsEverywhere();
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");
        section().click("Edit");
        dialog("Edit NAS").type("Name", "10.0.0.9");
        dialog("Edit NAS").finish("Save");
        radius.update("DELETE FROM nas WHERE nasname = '10.0.0.1'");

        dialog("Confirm NAS change").finish("Confirm");

        expectRefusal(section(), "Nas Name", "10.0.0.2");
        assertThat(query(radius, "SELECT nasname FROM nas")).containsExactly("10.0.0.2");
    }

    @Test
    void confirmedChangeOfADeletedNasGroupIsRefused() {
        insertTwoRowsEverywhere();
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");
        section().click("Edit");
        dialog("Edit NAS group").type("IP address", "10.0.0.9");
        dialog("Edit NAS group").finish("Save");
        radius.update("DELETE FROM radhuntgroup WHERE groupname = 'routers'");

        dialog("Confirm NAS group change").finish("Confirm");

        expectRefusal(section(), "Group Name", "switches");
        assertThat(query(radius, "SELECT groupname FROM radhuntgroup")).containsExactly("switches");
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "USERS,,Username,alice,Edit Radius user",
            "USER_GROUPS,,Name,staff,Edit Radius group",
            "ATTRIBUTES,Authentication attributes,Name,First,Edit authentication attribute",
            "ATTRIBUTES,Authorization attributes,Name,First,Edit authorization attribute",
            "SYSTEM_USERS,,Username,reader,Edit system user",
            "NAS,,Nas Name,10.0.0.1,Edit NAS",
            "NAS_GROUPS,,Group Name,routers,Edit NAS group"})
    void sameRowCanBeSavedAgainWithoutSelectingIt(Screen screen, String heading, String column, String row,
                                                  String title) {
        insertTwoRowsEverywhere();
        openAsAdmin(screen);
        Section section = section(heading);
        section.select(column, row);
        section.click("Edit");
        dialog(title).finish("Save");

        section.click("Edit");
        dialog(title).finish("Save");

        assertThat(notifications()).isEmpty();
    }

    private void expectRefusal(Section section, String column, String kept) {
        expectNotification("Error", "The record was deleted in the meantime, nothing was saved");
        section.expectColumn(column, kept);
        browser.eventually(() -> {
            assertThat(section.isEnabled("Edit")).isFalse();
            assertThat(section.isEnabled("Delete")).isFalse();
        });
        assertThat(openDialogs()).isZero();
    }

    private void insertTwoRowsEverywhere() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        insertAuthenticationAttribute("First", "one", false);
        insertAuthenticationAttribute("Second", "two", false);
        insertAuthorizationAttribute("First", "one", false);
        insertAuthorizationAttribute("Second", "two", false);
        insertNas("10.0.0.1", "core", "s3cret");
        insertNas("10.0.0.2", "edge", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        insertNasGroup("switches", "10.0.0.2", "2");
    }

}
