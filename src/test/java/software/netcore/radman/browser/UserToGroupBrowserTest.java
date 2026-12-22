package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import static org.assertj.core.api.Assertions.assertThat;

class UserToGroupBrowserTest extends BrowserTest {

    @Test
    void addsAUserToAGroup() {
        insertUser("alice", "first");
        insertUser("bob", "second");
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        openAsAdmin(Screen.USER_TO_GROUP);

        section().click("Add user to group");
        Dialog add = dialog("Add user to group");
        assertThat(add.labels()).containsExactly("Username", "Group name");
        add.choose("Username", "bob");
        add.choose("Group name", "guests");
        add.finish("Add");

        section().expectColumn("Username", "bob");
        section().expectColumn("Group Name", "guests");
        section().expectColumn("User In Radman", "true");
        section().expectColumn("Group In Radman", "true");
        assertThat(membershipRows()).containsExactly("bob guests");
        section().click("Add user to group");
        assertThat(dialog("Add user to group").value("Username")).isEmpty();
        assertThat(dialog("Add user to group").value("Group name")).isEmpty();
    }

    @Test
    void bothNamesAreRequired() {
        insertUser("alice", "first");
        insertGroup("staff", "everybody");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().click("Add user to group");
        Dialog add = dialog("Add user to group");
        assertThat(add.errors()).isEmpty();

        add.click("Add");

        add.expectErrors("Username: Username is required", "Group name: Group name is required");
        add.choose("Username", "alice");
        add.click("Add");
        add.expectErrors("Group name: Group name is required");
        add.finish("Cancel");
        assertThat(membershipRows()).isEmpty();
    }

    @Test
    void existingMembershipIsReportedAndCanBeCorrected() {
        insertUser("alice", "first");
        insertGroup("staff", "everybody");
        insertGroup("guests", "visitors");
        insertRadUserGroup("alice", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().click("Add user to group");
        Dialog add = dialog("Add user to group");
        add.choose("Username", "alice");
        add.choose("Group name", "staff");

        add.click("Add");

        add.expectErrors("Username: User already in the group");
        assertThat(membershipRows()).containsExactly("alice staff");
        add.choose("Group name", "guests");
        add.expectErrors();
        add.finish("Add");
        assertThat(membershipRows()).containsExactly("alice staff", "alice guests");
    }

    @Test
    void removesOnlyTheSelectedMembership() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "staff");
        insertRadUserGroup("bob", "guests");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().select("Group Name", "guests");

        section().click("Remove user from group");
        assertThat(dialog("Delete User to Group mapping").text())
                .contains("Are you sure you want to remove 'bob' from the group 'guests'?");
        dialog("Delete User to Group mapping").finish("Cancel");
        assertThat(membershipRows()).hasSize(3);
        section().click("Remove user from group");
        dialog("Delete User to Group mapping").finish("Delete");

        section().expectColumn("Username", "alice", "bob");
        section().expectColumn("Group Name", "staff", "staff");
        assertThat(membershipRows()).containsExactly("alice staff", "bob staff");
    }

    @Test
    void showsWhichNamesRadManKnows() {
        insertUser("alice", "first");
        insertGroup("staff", "everybody");
        insertRadUserGroup("alice", "unknown");
        insertRadUserGroup("bob", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);

        section().expectColumn("Username", "alice", "bob");
        section().expectColumn("User In Radman", "true", "false");
        section().expectColumn("Group In Radman", "false", "true");
    }

    @Test
    void searchFindsUsernameAndGroup() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "guests");
        insertRadUserGroup("carol", "guests");
        openAsAdmin(Screen.USER_TO_GROUP);

        section().search("guest");
        section().expectColumn("Username", "bob", "carol");
        section().search("ali");
        section().expectColumn("Username", "alice");
        section().search("");
        section().expectColumn("Username", "alice", "bob", "carol");
    }

}
