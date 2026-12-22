package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UsersBrowserTest extends BrowserTest {

    private List<String> users() {
        return query(radman, "SELECT username, description FROM radius_user ORDER BY id");
    }

    @Test
    void createsUsersOneAfterAnother() {
        openAsAdmin(Screen.USERS);

        section().click("Create");
        Dialog create = dialog("Create Radius user");
        assertThat(create.labels()).containsExactly("Username", "Description");
        create.type("Username", "alice");
        create.type("Description", "from the first floor");
        create.finish("Create");

        section().expectColumn("Username", "alice");
        section().click("Create");
        create = dialog("Create Radius user");
        assertThat(create.value("Username")).isEmpty();
        assertThat(create.value("Description")).isEmpty();
        assertThat(create.errors()).isEmpty();
        create.type("Username", "bob");
        create.finish("Create");

        section().expectColumn("Username", "alice", "bob");
        section().expectColumn("Description", "from the first floor", "");
        assertThat(users()).containsExactly("alice | from the first floor", "bob | ");
    }

    @Test
    void cancelledCreationSavesNothing() {
        openAsAdmin(Screen.USERS);
        section().click("Create");
        Dialog create = dialog("Create Radius user");
        create.type("Username", "alice");

        create.finish("Cancel");

        assertThat(users()).isEmpty();
        section().click("Create");
        assertThat(dialog("Create Radius user").value("Username")).isEmpty();
    }

    @Test
    void validatesTheUsername() {
        openAsAdmin(Screen.USERS);
        section().click("Create");
        Dialog create = dialog("Create Radius user");
        assertThat(create.errors()).isEmpty();

        create.click("Create");
        create.expectErrors("Username: Username is required");
        create.type("Username", "a");
        create.expectErrors("Username: Username length cannot be less than 2 and more than 64 characters");
        create.type("Username", repeat('a', 65));
        create.expectErrors("Username: Username length cannot be less than 2 and more than 64 characters");
        create.click("Create");
        assertThat(create.isOpen()).isTrue();
        assertThat(users()).isEmpty();

        create.type("Username", repeat('a', 64));
        create.expectErrors();
        create.finish("Create");
        assertThat(users()).containsExactly(repeat('a', 64) + " | ");
    }

    @Test
    void duplicateUsernameIsRefusedAndCanBeCorrected() {
        insertUser("alice", "first");
        openAsAdmin(Screen.USERS);
        section().click("Create");
        Dialog create = dialog("Create Radius user");
        create.type("Username", "alice");

        create.click("Create");

        expectGenericError();
        assertThat(create.value("Username")).isEqualTo("alice");
        assertThat(users()).containsExactly("alice | first");
        create.type("Username", "alice2");
        create.finish("Create");
        assertThat(users()).containsExactly("alice | first", "alice2 | ");
    }

    @Test
    void editSavesAndShowsTheNewValues() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        insertRadCheck("alice", "Class", ":=", "x");
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");

        section().click("Edit");
        Dialog edit = dialog("Edit Radius user");
        assertThat(edit.value("Username")).isEqualTo("alice");
        assertThat(edit.value("Description")).isEqualTo("first");
        edit.type("Username", "alice2");
        edit.type("Description", "changed");
        edit.finish("Save");

        section().expectColumn("Username", "alice2", "bob");
        section().expectColumn("Description", "changed", "second");
        assertThat(users()).containsExactly("alice2 | changed", "bob | second");
        assertThat(attributeRows("radcheck")).as("Radius keeps the old name").containsExactly("alice Class := x");
    }

    @Test
    void savedUserCanBeEditedAndDeletedWithoutSelectingItAgain() {
        insertUser("alice", "first");
        insertRadCheck("alice", "Class", ":=", "x");
        insertRadCheck("alice2", "Class", ":=", "y");
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");
        section().click("Edit");
        Dialog edit = dialog("Edit Radius user");
        edit.type("Username", "alice2");
        edit.finish("Save");
        section().expectColumn("Username", "alice2");

        section().click("Edit");
        assertThat(dialog("Edit Radius user").value("Username")).isEqualTo("alice2");
        dialog("Edit Radius user").finish("Cancel");
        section().click("Delete");
        Dialog delete = dialog("Delete Radius user");
        assertThat(delete.text()).contains("'alice2'");
        delete.setCheckbox("Remove from Radius", true);
        delete.finish("Delete");

        section().expectColumn("Username");
        assertThat(users()).isEmpty();
        assertThat(attributeRows("radcheck")).containsExactly("alice Class := x");
    }

    @Test
    void cancelledEditDoesNotRedirectADeletionToAnotherUser() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        insertRadiusRecords();
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");
        section().click("Edit");
        Dialog edit = dialog("Edit Radius user");
        edit.type("Username", "bob");
        edit.type("Description", "changed");

        edit.finish("Cancel");

        section().click("Edit");
        assertThat(dialog("Edit Radius user").value("Username")).isEqualTo("alice");
        assertThat(dialog("Edit Radius user").value("Description")).isEqualTo("first");
        edit.finish("Cancel");
        section().click("Delete");
        Dialog delete = dialog("Delete Radius user");
        assertThat(delete.text()).contains("'alice'");
        delete.setCheckbox("Remove from Radius", true);
        delete.finish("Delete");
        section().expectColumn("Username", "bob");
        assertThat(users()).containsExactly("bob | second");
        assertThat(attributeRows("radcheck")).containsExactly("bob Class := x");
        assertThat(attributeRows("radreply")).containsExactly("bob Class = x");
        assertThat(membershipRows()).containsExactly("bob staff");
    }

    @Test
    void failedEditChangesNothing() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");
        section().click("Edit");
        Dialog edit = dialog("Edit Radius user");
        edit.type("Username", "bob");

        edit.click("Save");

        expectGenericError();
        assertThat(edit.value("Username")).isEqualTo("bob");
        edit.finish("Cancel");
        assertThat(users()).containsExactly("alice | first", "bob | second");
        section().click("Delete");
        assertThat(dialog("Delete Radius user").text()).contains("'alice'");
    }

    @Test
    void editValidatesTheUsername() {
        insertUser("alice", "first");
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");
        section().click("Edit");
        Dialog edit = dialog("Edit Radius user");

        edit.type("Username", "");
        edit.click("Save");

        edit.expectErrors("Username: Username is required");
        assertThat(users()).containsExactly("alice | first");
    }

    @Test
    void userThatWasRenamedInTheMeantimeIsShownInsteadOfDeleted() {
        insertUser("alice", "first");
        insertRadCheck("alice", "Class", ":=", "x");
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");
        section().click("Delete");
        Dialog delete = dialog("Delete Radius user");
        delete.setCheckbox("Remove from Radius", true);
        radman.update("UPDATE radius_user SET username = 'alice2'");

        delete.finish("Delete");

        expectGenericError();
        section().expectColumn("Username", "alice2");
        assertThat(section().isEnabled("Delete")).isFalse();
        assertThat(attributeRows("radcheck")).containsExactly("alice Class := x");
    }

    @Test
    void deleteLeavesTheRadiusRecordsByDefault() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        insertRadiusRecords();
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");

        section().click("Delete");
        Dialog delete = dialog("Delete Radius user");
        assertThat(delete.text()).contains("Are you sure you want to delete 'alice' user?");
        assertThat(delete.isChecked("Remove from Radius")).isFalse();
        delete.finish("Delete");

        section().expectColumn("Username", "bob");
        assertThat(users()).containsExactly("bob | second");
        assertThat(attributeRows("radcheck")).containsExactly("alice Class := x", "bob Class := x");
    }

    @Test
    void deleteCanRemoveTheRadiusRecordsOfThatUser() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        insertRadiusRecords();
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");

        section().click("Delete");
        Dialog delete = dialog("Delete Radius user");
        delete.setCheckbox("Remove from Radius", true);
        delete.finish("Delete");

        section().expectColumn("Username", "bob");
        assertThat(attributeRows("radcheck")).containsExactly("bob Class := x");
        assertThat(attributeRows("radreply")).containsExactly("bob Class = x");
        assertThat(membershipRows()).containsExactly("bob staff");
    }

    @Test
    void cancelledDeletionKeepsTheUserAndForgetsTheCheckbox() {
        insertUser("alice", "first");
        openAsAdmin(Screen.USERS);
        section().select("Username", "alice");
        section().click("Delete");
        Dialog delete = dialog("Delete Radius user");
        delete.setCheckbox("Remove from Radius", true);

        delete.finish("Cancel");

        assertThat(users()).containsExactly("alice | first");
        section().click("Delete");
        assertThat(dialog("Delete Radius user").isChecked("Remove from Radius")).isFalse();
    }

    @Test
    void searchFindsUsernameAndDescription() {
        insertUser("alice", "first floor");
        insertUser("bob", "second floor");
        insertUser("carol", "alice's sister");
        openAsAdmin(Screen.USERS);
        section().expectColumn("Username", "alice", "bob", "carol");

        section().search("alice");
        section().expectColumn("Username", "alice", "carol");
        section().search("second");
        section().expectColumn("Username", "bob");
        section().search("nothing like this");
        section().expectColumn("Username");
        section().search("");
        section().expectColumn("Username", "alice", "bob", "carol");
    }

    @Test
    void loadsUnknownUsersFromRadius() {
        insertUser("alice", "first");
        insertRadCheck("alice", "Class", ":=", "x");
        insertRadCheck("bob", "Class", ":=", "x");
        insertRadReply("bob", "Class", "=", "x");
        insertRadReply("carol", "Class", "=", "x");
        openAsAdmin(Screen.USERS);

        section().click("Load from Radius");

        expectNotification("Users load result", "Loaded2Duplicate1Errored0");
        browser.eventually(() -> assertThat(section().column("Username"))
                .containsExactlyInAnyOrder("alice", "bob", "carol"));
        assertThat(query(radman, "SELECT username FROM radius_user ORDER BY username"))
                .containsExactly("alice", "bob", "carol");
    }

    @Test
    void gridLoadsRowsWhileScrolling() {
        for (int i = 1; i <= 120; i++) {
            insertUser(String.format("user%03d", i), "");
        }
        openAsAdmin(Screen.USERS);
        browser.eventually(() -> assertThat(section().size()).isEqualTo(120));
        assertThat(section().column("Username")).contains("user001").doesNotContain("user120");

        section().scrollTo(119);

        browser.eventually(() -> assertThat(section().column("Username")).contains("user110", "user120"));
    }

    private void insertRadiusRecords() {
        for (String username : new String[]{"alice", "bob"}) {
            insertRadCheck(username, "Class", ":=", "x");
            insertRadReply(username, "Class", "=", "x");
            insertRadUserGroup(username, "staff");
        }
    }

}
