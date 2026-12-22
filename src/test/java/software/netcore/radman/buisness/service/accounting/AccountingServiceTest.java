package software.netcore.radman.buisness.service.accounting;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.accounting.dto.AccountingDto;
import software.netcore.radman.buisness.service.accounting.dto.AccountingFilter;
import software.netcore.radman.support.IntegrationTest;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountingServiceTest extends IntegrationTest {

    private static final Pageable BY_USERNAME = PageRequest.of(0, 20, Sort.Direction.ASC, "username");
    private static final long START = 1_500_000_000_000L;

    @Autowired
    private AccountingService service;

    @BeforeEach
    void insertSessions() {
        insertSession("active", START, null);
        insertSession("finished", START, START + 60_000);
        insertSession("notstarted", null, null);
    }

    @Test
    void onlyActiveSessionsAreListedByDefault() {
        AccountingFilter filter = new AccountingFilter();

        assertThat(usernames(filter)).containsExactly("active");
        assertThat(service.countAccountingRecords(filter)).isEqualTo(1);
    }

    /** No condition at all remains then, which newer versions of Spring Data reject if it is passed as null. */
    @Test
    void everySessionIsListedAndCountedWithoutAnyFilter() {
        for (String noText : new String[]{null, ""}) {
            assertThat(service.pageAccountingRecords(searchAll(noText), BY_USERNAME)).hasSize(3);
            assertThat(service.countAccountingRecords(searchAll(noText))).isEqualTo(3);
        }
    }

    @Test
    void allSessionsAreListedOnRequest() {
        AccountingFilter filter = searchAll(null);

        assertThat(usernames(filter)).containsExactly("active", "finished", "notstarted");
        assertThat(service.countAccountingRecords(filter)).isEqualTo(3);
        assertThat(service.pageAccountingRecords(filter, PageRequest.of(1, 2, Sort.Direction.ASC, "username")))
                .extracting(AccountingDto::getUsername).containsExactly("notstarted");
    }

    @ParameterizedTest
    @CsvSource({
            "acctsessionid, session-x", "acctuniqueid, unique-x", "username, user-x", "realm, realm-x",
            "nasipaddress, 10.9.8.7", "nasportid, port-x", "nasporttype, porttype-x", "acctinterval, 98761",
            "acctsessiontime, 98762", "acctauthentic, auth-x", "connectinfo_start, start-x",
            "connectinfo_stop, stop-x", "acctinputoctets, 98763", "acctoutputoctets, 98764",
            "calledstationid, called-x", "callingstationid, calling-x", "acctterminatecause, cause-x",
            "servicetype, service-x", "framedprotocol, protocol-x", "framedipaddress, 10.6.5.4"})
    void searchLooksInEveryTextAndNumberColumn(String column, String value) {
        radius.update("UPDATE radacct SET " + column + " = ? WHERE username = 'active'", value);
        AccountingFilter filter = new AccountingFilter();
        filter.setSearchText(value.substring(1));

        assertThat(service.countAccountingRecords(filter)).isEqualTo(1);
        assertThat(service.pageAccountingRecords(filter, BY_USERNAME)).hasSize(1);
    }

    @Test
    void searchTextAndActiveFilterAreCombined() {
        AccountingFilter activeOnly = new AccountingFilter();
        activeOnly.setSearchText("finish");

        assertThat(usernames(activeOnly)).isEmpty();
        assertThat(usernames(searchAll("finish"))).containsExactly("finished");
    }

    @Test
    void settingStopTimeEndsTheSession() throws NotFoundException {
        Date stop = new Date(START + 90_000);

        AccountingDto updated = service.setAcctStopTime(session("active"), stop);

        assertThat(updated.getAcctStopTime()).isEqualTo(stop);
        assertThat(updated.getAcctSessionTime()).isEqualTo(90);
        assertThat(row("active")).containsEntry("acctstoptime", new Timestamp(stop.getTime()))
                .containsEntry("acctupdatetime", new Timestamp(stop.getTime()))
                .containsEntry("acctstarttime", new Timestamp(START))
                .containsEntry("acctsessiontime", 90)
                .containsEntry("acctterminatecause", "");
        assertThat(service.countAccountingRecords(new AccountingFilter())).isZero();
    }

    @Test
    void stopTimeBeforeTheStartGivesZeroSessionTime() throws NotFoundException {
        service.setAcctStopTime(session("active"), new Date(START - 1_000));

        assertThat(row("active")).containsEntry("acctstoptime", new Timestamp(START - 1_000))
                .containsEntry("acctsessiontime", 0);
    }

    @Test
    void stopTimeOfSessionWithoutStartGivesZeroSessionTime() throws NotFoundException {
        service.setAcctStopTime(session("notstarted"), new Date(START));

        assertThat(row("notstarted")).containsEntry("acctsessiontime", 0);
    }

    @Test
    void settingStopTimeOfMissingRecordFails() {
        AccountingDto session = session("active");
        radius.update("DELETE FROM radacct");

        assertThatThrownBy(() -> service.setAcctStopTime(session, new Date()))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Accounting record not found");
    }

    /** The record is deleted between the check and the write. It must not be inserted again. */
    @Test
    void sessionDeletedWhileItsStopTimeIsSetDoesNotComeBack() {
        AccountingDto active = session("active");
        Date stopTime = new Date(START + 60_000) {
            @Override
            public Instant toInstant() {
                CompletableFuture.runAsync(() -> radius.update("DELETE FROM radacct")).join();
                return super.toInstant();
            }
        };

        assertThatThrownBy(() -> service.setAcctStopTime(active, stopTime))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(radius.queryForObject("SELECT COUNT(*) FROM radacct", Integer.class)).isZero();
    }

    private void insertSession(String username, Long start, Long stop) {
        radius.update("INSERT INTO radacct (acctuniqueid, username, acctstarttime, acctstoptime) VALUES (?, ?, ?, ?)",
                username, username, start == null ? null : new Timestamp(start),
                stop == null ? null : new Timestamp(stop));
    }

    private AccountingDto session(String username) {
        return service.pageAccountingRecords(searchAll(username), BY_USERNAME).getContent().get(0);
    }

    private Map<String, Object> row(String username) {
        return radius.queryForMap("SELECT * FROM radacct WHERE username = ?", username);
    }

    private List<String> usernames(AccountingFilter filter) {
        return service.pageAccountingRecords(filter, BY_USERNAME).map(AccountingDto::getUsername).getContent();
    }

    private static AccountingFilter searchAll(String searchText) {
        AccountingFilter filter = new AccountingFilter();
        filter.setSearchText(searchText);
        filter.setSearchOnlyActiveSessions(false);
        return filter;
    }

}
