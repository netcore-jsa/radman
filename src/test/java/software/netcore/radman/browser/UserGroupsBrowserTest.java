package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserGroupsBrowserTest extends BrowserTest {

    private List<String> groups() {
        return query(radman, "SELECT name, description FROM radius_group ORDER BY id");
    }

    @Test
    void headingNamesTheScreen() {
        openAsAdmin(Screen.USER_GROUPS);

        assertThat(browser.<List<String>>js("return deepAll(document, 'h3').map(text)")).containsExactly("User groups");
    }

    @Test
    void createsGroups() {
        openAsAdmin(Screen.USER_GROUPS);

        section().click("Create");
        Dialog create = dialog("Create Radius group");
        assertThat(create.labels()).containsExactly("Name", "Description");
        create.type("Name", "staff");
        create.type("Description", "everybody");
        create.finish("Create");
        section().expectColumn("Name", "staff");
        section().click("Create");
        create = dialog("Create Radius group");
        assertThat(create.value("Name")).isEmpty();
        create.type("Name", "guests");
        create.finish("Create");

        section().expectColumn("Name", "staff", "guests");
        section().expectColumn("Description", "everybody", "");
        assertThat(groups()).containsExactly("staff | everybody", "guests | ");
    }

    @Test
    void validatesTheName() {
        openAsAdmin(Screen.USER_GROUPS);
        section().click("Create");
        Dialog create = dialog("Create Radius group");
        assertThat(create.errors()).isEmpty();

        create.click("Create");
        create.expectErrors("Name: Name is required");
        create.type("Name", "a");
        create.expectErrors("Name: Name length cannot be less than 2 and more than 64 characters");
        create.type("Name", repeat('a', 65));
        create.expectErrors("Name: Name length cannot be less than 2 and more than 64 characters");
        create.type("Name", "ab");
        create.expectErrors();

        create.finish("Cancel");
        assertThat(groups()).isEmpty();
    }

    @Test
    void duplicateNameIsRefused() {
        insertGroup("staff", "everybody");
        openAsAdmin(Screen.USER_GROUPS);
        section().click("Create");
        Dialog create = dialog("Create Radius group");
        create.type("Name", "staff");

        create.click("Create");

        expectGenericError();
        assertThat(create.isOpen()).isTrue();
        assertThat(groups()).containsExactly("staff | everybody");
    }

    @Test
    void editSavesAndShowsTheNewValues() {
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        openAsAdmin(Screen.USER_GROUPS);
        section().select("Name", "staff");

        section().click("Edit");
        Dialog edit = dialog("Edit Radius group");
        assertThat(edit.value("Name")).isEqualTo("staff");
        assertThat(edit.value("Description")).isEqualTo("everybody");
        edit.type("Name", "staff2");
        edit.type("Description", "changed");
        edit.finish("Save");

        section().expectColumn("Name", "staff2", "guests");
        section().expectColumn("Description", "changed", "visitors");
        assertThat(groups()).containsExactly("staff2 | changed", "guests | visitors");
    }

    @Test
    void savedGroupCanBeEditedAndDeletedWithoutSelectingItAgain() {
        insertGroup("staff", "everybody");
        openAsAdmin(Screen.USER_GROUPS);
        section().select("Name", "staff");
        section().click("Edit");
        Dialog edit = dialog("Edit Radius group");
        edit.type("Name", "staff2");
        edit.finish("Save");
        section().expectColumn("Name", "staff2");

        section().click("Edit");
        assertThat(dialog("Edit Radius group").value("Name")).isEqualTo("staff2");
        dialog("Edit Radius group").finish("Cancel");
        section().click("Delete");
        assertThat(dialog("Delete Radius group").text()).contains("'staff2'");
        dialog("Delete Radius group").finish("Delete");

        section().expectColumn("Name");
        assertThat(groups()).isEmpty();
    }

    @Test
    void cancelledEditDoesNotRedirectADeletionToAnotherGroup() {
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        insertRadiusRecords();
        openAsAdmin(Screen.USER_GROUPS);
        section().select("Name", "staff");
        section().click("Edit");
        Dialog edit = dialog("Edit Radius group");
        edit.type("Name", "guests");
        edit.type("Description", "changed");

        edit.finish("Cancel");

        section().click("Edit");
        assertThat(dialog("Edit Radius group").value("Name")).isEqualTo("staff");
        assertThat(dialog("Edit Radius group").value("Description")).isEqualTo("everybody");
        edit.finish("Cancel");
        section().click("Delete");
        Dialog delete = dialog("Delete Radius group");
        assertThat(delete.text()).contains("'staff'");
        delete.setCheckbox("Remove from Radius", true);
        delete.finish("Delete");
        section().expectColumn("Name", "guests");
        assertThat(groups()).containsExactly("guests | visitors");
        assertThat(attributeRows("radgroupcheck")).containsExactly("guests Class := x");
        assertThat(attributeRows("radgroupreply")).containsExactly("guests Class = x");
        assertThat(membershipRows()).containsExactly("alice guests");
    }

    @Test
    void groupThatWasRenamedInTheMeantimeIsShownInsteadOfDeleted() {
        insertGroup("staff", "everybody");
        insertRadGroupCheck("staff", "Class", ":=", "x");
        openAsAdmin(Screen.USER_GROUPS);
        section().select("Name", "staff");
        section().click("Delete");
        Dialog delete = dialog("Delete Radius group");
        delete.setCheckbox("Remove from Radius", true);
        radman.update("UPDATE radius_group SET name = 'employees'");

        delete.finish("Delete");

        expectGenericError();
        section().expectColumn("Name", "employees");
        assertThat(section().isEnabled("Delete")).isFalse();
        assertThat(attributeRows("radgroupcheck")).containsExactly("staff Class := x");
    }

    @Test
    void deleteLeavesTheRadiusRecordsByDefault() {
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        insertRadiusRecords();
        openAsAdmin(Screen.USER_GROUPS);
        section().select("Name", "staff");

        section().click("Delete");
        Dialog delete = dialog("Delete Radius group");
        assertThat(delete.text()).contains("Are you sure you want to delete 'staff' user group?");
        assertThat(delete.isChecked("Remove from Radius")).isFalse();
        delete.finish("Delete");

        section().expectColumn("Name", "guests");
        assertThat(groups()).containsExactly("guests | visitors");
        assertThat(attributeRows("radgroupcheck")).containsExactly("staff Class := x", "guests Class := x");
        assertThat(membershipRows()).containsExactly("alice staff", "alice guests");
    }

    @Test
    void deleteCanRemoveTheRadiusRecordsOfThatGroup() {
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        insertRadiusRecords();
        openAsAdmin(Screen.USER_GROUPS);
        section().select("Name", "staff");

        section().click("Delete");
        Dialog delete = dialog("Delete Radius group");
        delete.setCheckbox("Remove from Radius", true);
        delete.finish("Delete");

        section().expectColumn("Name", "guests");
        assertThat(attributeRows("radgroupcheck")).containsExactly("guests Class := x");
        assertThat(attributeRows("radgroupreply")).containsExactly("guests Class = x");
        assertThat(membershipRows()).containsExactly("alice guests");
    }

    @Test
    void cancelledDeletionKeepsTheGroup() {
        insertGroup("staff", "everybody");
        openAsAdmin(Screen.USER_GROUPS);
        section().select("Name", "staff");

        section().click("Delete");
        dialog("Delete Radius group").finish("Cancel");

        assertThat(groups()).containsExactly("staff | everybody");
    }

    @Test
    void searchFindsNameAndDescription() {
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        insertGroup("night shift", "part of staff");
        openAsAdmin(Screen.USER_GROUPS);
        section().expectColumn("Name", "staff", "guests", "night shift");

        section().search("staff");
        section().expectColumn("Name", "staff", "night shift");
        section().search("visit");
        section().expectColumn("Name", "guests");
        section().search("nothing like this");
        section().expectColumn("Name");
        section().search("");
        section().expectColumn("Name", "staff", "guests", "night shift");
    }

    @Test
    void loadsUnknownGroupsFromRadius() {
        insertGroup("staff", "everybody");
        insertRadiusRecords();
        openAsAdmin(Screen.USER_GROUPS);

        section().click("Load from Radius");

        expectNotification("Groups load result", "Loaded1Duplicate1Errored0");
        section().expectColumn("Name", "staff", "guests");
        assertThat(query(radman, "SELECT name FROM radius_group ORDER BY id")).containsExactly("staff", "guests");
    }

    private void insertRadiusRecords() {
        for (String group : new String[]{"staff", "guests"}) {
            insertRadGroupCheck(group, "Class", ":=", "x");
            insertRadGroupReply(group, "Class", "=", "x");
            insertRadUserGroup("alice", group);
        }
    }

}
