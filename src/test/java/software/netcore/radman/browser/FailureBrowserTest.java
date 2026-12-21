package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;
import software.netcore.radman.browser.support.Section;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every action that fails tells the user so.
 */
class FailureBrowserTest extends BrowserTest {

    @Test
    void stopTimeOfASessionThatIsGone() {
        insertSession("s1", "alice", Instant.parse("2026-03-01T10:00:00Z"), null);
        openAsAdmin(Screen.ACCOUNTING);
        section().select("Username", "alice");
        section().click("Set Acct Stop Time");
        Dialog stop = dialog("Set Acct Stop Time");
        stop.type("Timestamp", "1772366400");
        radius.update("DELETE FROM radacct");

        stop.click("Set");

        expectGenericError();
        assertThat(stop.isOpen()).isTrue();
        assertThat(stop.value("Timestamp")).isEqualTo("1772366400");
    }

    @Test
    void deleteOfASystemUserThatIsGone() {
        openAsAdmin(Screen.SYSTEM_USERS);
        section().select("Username", READER);
        section().click("Delete");
        radman.update("DELETE FROM system_user WHERE username = ?", READER);

        dialog("Delete system user").finish("Confirm");

        expectGenericError();
    }

    @Test
    void confirmedChangeOfANas() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS);
        section().select("Nas Name", "10.0.0.1");
        section().click("Edit");
        dialog("Edit NAS").type("Name", "10.0.0.9");
        dialog("Edit NAS").finish("Save");

        radius.execute("ALTER TABLE nas ADD CONSTRAINT refuse_change CHECK (nasname <> '10.0.0.9')");
        try {
            dialog("Confirm NAS change").finish("Confirm");
        } finally {
            radius.execute("ALTER TABLE nas DROP CONSTRAINT refuse_change");
        }

        expectGenericError();
        section().expectColumn("Nas Name", "10.0.0.1");
    }

    @Test
    void confirmedChangeOfANasGroup() {
        insertNas("10.0.0.1", "core", "s3cret");
        insertNasGroup("routers", "10.0.0.1", "1");
        openAsAdmin(Screen.NAS_GROUPS);
        section().select("Group Name", "routers");
        section().click("Edit");
        dialog("Edit NAS group").type("IP address", "10.0.0.9");
        dialog("Edit NAS group").finish("Save");

        radius.execute("ALTER TABLE radhuntgroup ADD CONSTRAINT refuse_change CHECK (nasipaddress <> '10.0.0.9')");
        try {
            dialog("Confirm NAS group change").finish("Confirm");
        } finally {
            radius.execute("ALTER TABLE radhuntgroup DROP CONSTRAINT refuse_change");
        }

        expectGenericError();
        section().expectColumn("Nas Ip Address", "10.0.0.1");
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"USERS,,radcheck", "USER_GROUPS,,radgroupcheck", "ATTRIBUTES,Authentication attributes,radcheck",
            "ATTRIBUTES,Authorization attributes,radreply"})
    void loadFromRadius(Screen screen, String heading, String table) {
        openAsAdmin(screen);
        Section section = section(heading);

        radius.execute("ALTER TABLE " + table + " RENAME TO hidden_table");
        try {
            section.click("Load from Radius");
        } finally {
            radius.execute("ALTER TABLE hidden_table RENAME TO " + table);
        }

        expectGenericError();
    }

}
