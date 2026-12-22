package software.netcore.radman.browser;

import org.junit.jupiter.api.Test;
import software.netcore.radman.browser.support.BrowserTest;
import software.netcore.radman.browser.support.Dialog;
import software.netcore.radman.browser.support.Screen;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

import static org.assertj.core.api.Assertions.assertThat;

class AccountingBrowserTest extends BrowserTest {

    private static final Instant START = Instant.parse("2026-03-01T10:00:00Z");

    private Instant stopTime(String sessionId) {
        Timestamp stop = radius.queryForObject("SELECT acctstoptime FROM radacct WHERE acctsessionid = ?",
                Timestamp.class, sessionId);
        return stop == null ? null : stop.toInstant();
    }

    private Integer sessionTime(String sessionId) {
        return radius.queryForObject("SELECT acctsessiontime FROM radacct WHERE acctsessionid = ?", Integer.class,
                sessionId);
    }

    private static String shown(Instant time) {
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
                .format(time.atZone(ZoneId.systemDefault()));
    }

    @Test
    void showsActiveSessionsUntilTheFilterIsSwitchedOff() {
        insertSession("s1", "alice", START, null);
        insertSession("s2", "bob", START.plusSeconds(60), START.plusSeconds(120));
        insertSession("s3", "carol", START.plusSeconds(180), null);
        openAsAdmin(Screen.ACCOUNTING);
        assertThat(section().isChecked("Filter only active sessions")).isTrue();
        section().expectColumn("Username", "carol", "alice");

        section().setCheckbox("Filter only active sessions", false);
        section().expectColumn("Username", "carol", "bob", "alice");
        section().expectColumn("Acct Start Time", shown(START.plusSeconds(180)), shown(START.plusSeconds(60)),
                shown(START));
        section().expectColumn("Acct Stop Time", "", shown(START.plusSeconds(120)), "");

        section().setCheckbox("Filter only active sessions", true);
        section().expectColumn("Username", "carol", "alice");
    }

    @Test
    void showsTheSessionTimeInHours() {
        insertSession("s1", "alice", START, START.plusSeconds(3600));
        insertSession("s2", "bob", START.plusSeconds(60), START.plusSeconds(60 + 90061));
        openAsAdmin(Screen.ACCOUNTING);
        section().setCheckbox("Filter only active sessions", false);

        section().expectColumn("Acct Session Time", "25:01:01.000", "01:00:00.000");
    }

    @Test
    void showsTheRealm() {
        insertSession("s1", "alice", START, null);
        radius.update("UPDATE radacct SET realm = 'example.org'");
        openAsAdmin(Screen.ACCOUNTING);

        section().expectColumn("Realm", "example.org");
    }

    @Test
    void searchIsCombinedWithTheFilter() {
        insertSession("s1", "alice", START, null);
        insertSession("s2", "alice", START.plusSeconds(60), START.plusSeconds(120));
        insertSession("s3", "bob", START.plusSeconds(180), null);
        openAsAdmin(Screen.ACCOUNTING);

        section().search("ali");
        section().expectColumn("Acct Session Id", "s1");
        section().setCheckbox("Filter only active sessions", false);
        section().expectColumn("Acct Session Id", "s2", "s1");
        section().search("station-s3");
        section().expectColumn("Acct Session Id", "s3");
        section().search("");
        section().expectColumn("Acct Session Id", "s3", "s2", "s1");
    }

    @Test
    void sessionThatTheSearchOrTheFilterHidesIsNoLongerSelected() {
        insertSession("s1", "alice", START, null);
        insertSession("s2", "bob", START.plusSeconds(60), START.plusSeconds(120));
        openAsAdmin(Screen.ACCOUNTING);
        section().setCheckbox("Filter only active sessions", false);
        section().select("Username", "bob");
        assertThat(section().isEnabled("Set Acct Stop Time")).isTrue();

        section().setCheckbox("Filter only active sessions", true);
        section().expectColumn("Username", "alice");
        assertThat(section().isEnabled("Set Acct Stop Time")).isFalse();

        section().select("Username", "alice");
        section().search("nobody");
        section().expectColumn("Username");
        assertThat(section().isEnabled("Set Acct Stop Time")).isFalse();
    }

    @Test
    void setsTheStopTimeOfTheSelectedSession() {
        insertSession("s1", "alice", START, null);
        insertSession("s2", "bob", START.plusSeconds(60), null);
        openAsAdmin(Screen.ACCOUNTING);
        assertThat(section().isEnabled("Set Acct Stop Time")).isFalse();
        section().select("Username", "alice");

        section().click("Set Acct Stop Time");
        Dialog stop = dialog("Set Acct Stop Time");
        assertThat(stop.value("Timestamp")).isEmpty();
        assertThat(stop.isChecked("Now")).isFalse();
        stop.type("Timestamp", String.valueOf(START.plusSeconds(3600).getEpochSecond()));
        stop.finish("Set");

        section().expectColumn("Acct Stop Time", "", shown(START.plusSeconds(3600)));
        assertThat(stopTime("s1")).isEqualTo(START.plusSeconds(3600));
        assertThat(sessionTime("s1")).isEqualTo(3600);
        assertThat(radius.queryForObject("SELECT acctupdatetime FROM radacct WHERE acctsessionid = 's1'",
                Timestamp.class).toInstant()).isEqualTo(START.plusSeconds(3600));
        assertThat(stopTime("s2")).isNull();
    }

    @Test
    void stopTimeCanBeNow() {
        insertSession("s1", "alice", START, null);
        openAsAdmin(Screen.ACCOUNTING);
        section().select("Username", "alice");
        section().click("Set Acct Stop Time");
        Dialog stop = dialog("Set Acct Stop Time");
        long before = Instant.now().getEpochSecond();

        stop.setCheckbox("Now", true);
        browser.eventually(() -> assertThat(stop.value("Timestamp")).isNotEmpty());
        stop.finish("Set");

        assertThat(stopTime("s1").getEpochSecond()).isBetween(before, Instant.now().getEpochSecond());
    }

    @Test
    void stopTimeBeforeTheStartGivesASessionTimeOfZero() {
        insertSession("s1", "alice", START, null);
        openAsAdmin(Screen.ACCOUNTING);
        section().select("Username", "alice");
        section().click("Set Acct Stop Time");
        Dialog stop = dialog("Set Acct Stop Time");

        stop.type("Timestamp", String.valueOf(START.minusSeconds(10).getEpochSecond()));
        stop.finish("Set");

        assertThat(stopTime("s1")).isEqualTo(START.minusSeconds(10));
        assertThat(sessionTime("s1")).isZero();
    }

    @Test
    void stopTimeMustBeANumber() {
        insertSession("s1", "alice", START, null);
        openAsAdmin(Screen.ACCOUNTING);
        section().select("Username", "alice");
        section().click("Set Acct Stop Time");
        Dialog stop = dialog("Set Acct Stop Time");

        stop.type("Timestamp", "yesterday");
        stop.expectErrors("Timestamp: Timestamp number is required");
        stop.click("Set");
        assertThat(stop.isOpen()).isTrue();
        stop.finish("Cancel");

        assertThat(stopTime("s1")).isNull();
        section().click("Set Acct Stop Time");
        assertThat(stop.value("Timestamp")).isEmpty();
        assertThat(stop.errors()).isEmpty();
    }

}
