package software.netcore.radman.browser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Combo boxes load 50 entries at a time, so the lists here are longer than two such pages. The last page is requested
 * with offset 100 and limit 23, so a page number calculated from the two would be wrong.
 */
class ComboBoxPagingBrowserTest extends BrowserTest {

    private static final int ENTRIES = 123;

    @BeforeEach
    void insertEntries() {
        for (int i = 1; i <= ENTRIES; i++) {
            insertUser(entry("user", i), "");
            insertGroup(entry("group", i), "");
            insertAuthenticationAttribute(entry("check", i), "", false);
            insertAuthorizationAttribute(entry("reply", i), "", false);
        }
    }

    private static String entry(String prefix, int number) {
        return String.format("%s%03d", prefix, number);
    }

    @Test
    void addUserToGroupOffersEveryUserAndGroup() {
        openAsAdmin(Screen.USER_TO_GROUP);
        section().click("Add user to group");
        Dialog add = dialog("Add user to group");

        chooseByScrolling(add, "Username", "user");
        chooseByScrolling(add, "Group name", "group");
        add.finish("Add");

        assertThat(membershipRows()).containsExactly("user123 group123");
    }

    @Test
    void assignAuthenticationAttributeOffersEveryUserAndAttribute() {
        openAsAdmin(Screen.AUTH);
        section("Authentication").click("Assign attribute");
        Dialog assign = dialog("Assign authentication attribute");

        chooseByScrolling(assign, "Username", "user");
        chooseByScrolling(assign, "Attribute", "check");
        assign.choose("Operation", ":=");
        assign.type("Value", "x");
        assign.finish("Assign");

        assertThat(attributeRows("radcheck")).containsExactly("user123 check123 := x");
    }

    @Test
    void assignAuthorizationAttributeOffersEveryGroupAndAttribute() {
        openAsAdmin(Screen.AUTH);
        section("Authorization").click("Assign attribute");
        Dialog assign = dialog("Assign authorization attribute");
        assign.choose("Type", "group");

        chooseByScrolling(assign, "Group name", "group");
        chooseByScrolling(assign, "Attribute", "reply");
        assign.choose("Operation", "=");
        assign.type("Value", "x");
        assign.finish("Assign");

        assertThat(attributeRows("radgroupreply")).containsExactly("group123 reply123 = x");
    }

    @Test
    void filterFindsAnEntryBeyondTheFirstPage() {
        openAsAdmin(Screen.USER_TO_GROUP);
        section().click("Add user to group");
        Dialog add = dialog("Add user to group");

        add.choose("Username", "user115");
        add.choose("Group name", "group099");
        add.finish("Add");

        assertThat(membershipRows()).containsExactly("user115 group099");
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
