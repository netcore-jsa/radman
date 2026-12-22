package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import static org.assertj.core.api.Assertions.assertThat;

class UserToGroupBrowserTest extends BrowserTest {

    private static final int CHECKBOX = 0;
    private static final int USERNAME = 1;
    private static final int GROUP_NAME = 2;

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

    @Test
    void removesAllSelectedMemberships() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "guests");
        insertRadUserGroup("carol", "staff");
        insertRadUserGroup("dave", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().expectColumn("Username", "alice", "bob", "carol", "dave");
        section().clickCell(2, CHECKBOX);
        section().clickCell(0, CHECKBOX);
        section().clickCell(1, CHECKBOX);

        section().click("Remove user from group");

        Dialog remove = dialog("Delete User to Group mapping");
        assertThat(remove.text()).contains("Are you sure you want to remove these 3 memberships?"
                + "'alice' from the group 'staff'"
                + "'bob' from the group 'guests'"
                + "'carol' from the group 'staff'").doesNotContain("dave");
        remove.finish("Cancel");
        assertThat(membershipRows()).hasSize(4);

        section().click("Remove user from group");
        dialog("Delete User to Group mapping").finish("Delete");

        section().expectColumn("Username", "dave");
        assertThat(membershipRows()).containsExactly("dave staff");
        assertThat(section().isEnabled("Remove user from group")).isFalse();
    }

    /** A click beside the dialog would close it, so a script selects the row as the grid itself would. */
    @Test
    void removesWhatTheDialogShowedNotWhatIsSelectedLater() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().clickCell(0, CHECKBOX);
        section().click("Remove user from group");
        dialog("Delete User to Group mapping");

        browser.js("const grid = document.querySelector('vaadin-grid');"
                + "grid.$connector.doSelection(gridRows(grid)[1]._item, true)");
        browser.settle();
        assertThat(section().selected("Username")).containsExactly("alice", "bob");
        dialog("Delete User to Group mapping").finish("Delete");

        section().expectColumn("Username", "bob");
        assertThat(membershipRows()).containsExactly("bob staff");
    }

    @Test
    void buttonNeedsAtLeastOneSelectedRow() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().expectColumn("Username", "alice", "bob");
        assertThat(section().isEnabled("Remove user from group")).isFalse();

        section().clickCell(0, CHECKBOX);
        section().clickCell(1, CHECKBOX);
        section().clickCell(0, CHECKBOX);
        assertThat(section().isEnabled("Remove user from group")).isTrue();
        section().clickCell(1, CHECKBOX);

        assertThat(section().isEnabled("Remove user from group")).isFalse();
    }

    @Test
    void membershipRemovedBySomebodyElseDoesNotStopTheOthers() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().clickCell(0, CHECKBOX);
        section().clickCell(1, CHECKBOX);
        section().click("Remove user from group");
        radius.update("DELETE FROM radusergroup WHERE username = 'alice'");

        dialog("Delete User to Group mapping").finish("Delete");

        browser.eventually(() -> assertThat(section().rows()).isEmpty());
        assertThat(membershipRows()).isEmpty();
        assertThat(notifications()).isEmpty();
    }

    @Test
    void failedRemovalKeepsAllMemberships() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().clickCell(0, CHECKBOX);
        section().clickCell(1, CHECKBOX);
        section().click("Remove user from group");

        // MySQL wants the exact type of the column, and ignores a REFERENCES that is not a constraint of the table
        boolean mysql = radius.execute((ConnectionCallback<String>) connection ->
                connection.getMetaData().getDatabaseProductName()).equals("MySQL");
        radius.execute("CREATE TABLE protection (id INT" + (mysql ? " UNSIGNED" : "")
                + ", FOREIGN KEY (id) REFERENCES radusergroup (id))");
        try {
            radius.update("INSERT INTO protection SELECT id FROM radusergroup WHERE username = 'bob'");
            dialog("Delete User to Group mapping").finish("Delete");
            expectGenericError();
        } finally {
            radius.execute("DROP TABLE protection");
        }

        assertThat(membershipRows()).containsExactly("alice staff", "bob staff");
        section().expectColumn("Username", "alice", "bob");
    }

    @Test
    void selectionSurvivesScrolling() {
        for (int i = 100; i < 300; i++) {
            insertRadUserGroup("user" + i, "staff");
        }
        openAsAdmin(Screen.USER_TO_GROUP);
        section().clickCell(0, CHECKBOX);
        section().scrollTo(199);
        browser.eventually(() -> assertThat(section().column("Username")).contains("user299"));
        section().clickCell(section().column("Username").indexOf("user299"), CHECKBOX);
        section().scrollTo(0);
        browser.eventually(() -> assertThat(section().selected("Username")).containsExactly("user100"));

        section().click("Remove user from group");

        assertThat(dialog("Delete User to Group mapping").text()).contains("remove these 2 memberships?",
                "'user100' from the group 'staff'", "'user299' from the group 'staff'");
        dialog("Delete User to Group mapping").finish("Cancel");
        section().clickCell(0, CHECKBOX);
        section().click("Remove user from group");
        dialog("Delete User to Group mapping").finish("Delete");
        browser.eventually(() -> assertThat(membershipRows()).hasSize(199).contains("user100 staff")
                .doesNotContain("user299 staff"));
    }

    /** The flags of a row are not part of what the row is, so a change of them does not lose the selection. */
    @Test
    void rowStaysSelectedWhenRadManLearnsItsNames() {
        insertRadUserGroup("alice", "staff");
        insertUser("bob", "second");
        insertGroup("guests", "visitors");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().clickCell(0, CHECKBOX);
        insertUser("alice", "first");

        section().click("Add user to group");
        Dialog add = dialog("Add user to group");
        add.choose("Username", "bob");
        add.choose("Group name", "guests");
        add.finish("Add");

        section().expectColumn("User In Radman", "true", "true");
        assertThat(section().selected("Username")).containsExactly("alice");
        section().clickCell(0, CHECKBOX);
        assertThat(section().isEnabled("Remove user from group")).isFalse();
    }

    @Test
    void longListOfMembershipsScrolls() {
        for (int i = 10; i < 30; i++) {
            insertRadUserGroup("user" + i, "staff");
        }
        openAsAdmin(Screen.USER_TO_GROUP);
        for (int i = 0; i < 20; i++) {
            section().clickCell(i, CHECKBOX);
        }

        section().click("Remove user from group");

        dialog("Delete User to Group mapping");
        browser.eventually(() -> assertThat(browser.<Boolean>js("const list = dialog(arguments[0])"
                        + ".querySelector('.memberships');"
                        + "return list.scrollHeight > list.clientHeight && list.clientHeight <= innerHeight / 2",
                "Delete User to Group mapping")).isTrue());
    }

    @Test
    void rowClickSelectsAndUnselectsWithoutTouchingTheOtherRows() {
        insertRadUserGroup("alice", "staff");
        insertRadUserGroup("bob", "staff");
        insertRadUserGroup("carol", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().expectColumn("Username", "alice", "bob", "carol");

        section().clickCell(0, USERNAME);
        section().clickCell(1, GROUP_NAME);
        section().clickCell(2, USERNAME);
        assertThat(section().selected("Username")).containsExactly("alice", "bob", "carol");
        section().clickCell(1, USERNAME);
        assertThat(section().selected("Username")).containsExactly("alice", "carol");
        section().clickCell(1, CHECKBOX);
        assertThat(section().selected("Username")).containsExactly("alice", "bob", "carol");
        section().clickCell(1, CHECKBOX);
        assertThat(section().selected("Username")).containsExactly("alice", "carol");

        section().click("Remove user from group");
        assertThat(dialog("Delete User to Group mapping").text()).contains("remove these 2 memberships?",
                "'alice' from the group 'staff'", "'carol' from the group 'staff'").doesNotContain("bob");
        dialog("Delete User to Group mapping").finish("Delete");

        section().expectColumn("Username", "bob");
        assertThat(membershipRows()).containsExactly("bob staff");
        assertThat(section().isEnabled("Remove user from group")).isFalse();
    }

    @Test
    void buttonFollowsRowClicks() {
        insertRadUserGroup("alice", "staff");
        openAsAdmin(Screen.USER_TO_GROUP);
        section().expectColumn("Username", "alice");

        section().clickCell(0, USERNAME);
        assertThat(section().isEnabled("Remove user from group")).isTrue();
        section().clickCell(0, USERNAME);

        assertThat(section().isEnabled("Remove user from group")).isFalse();
    }

    @Test
    void readOnlyUserCanSelectButNotRemove() {
        insertRadUserGroup("alice", "staff");
        open(Screen.USER_TO_GROUP, READER);
        section().expectColumn("Username", "alice");

        section().clickCell(0, USERNAME);

        assertThat(section().selected("Username")).containsExactly("alice");
        assertThat(section().isEnabled("Remove user from group")).isFalse();
        section().forceClick("Remove user from group");
        assertThat(openDialogs()).isZero();
        assertThat(membershipRows()).containsExactly("alice staff");
    }

}
