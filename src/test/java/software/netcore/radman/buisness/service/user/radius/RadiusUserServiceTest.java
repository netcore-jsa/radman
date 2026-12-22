package software.netcore.radman.buisness.service.user.radius;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.exception.NotFoundException;
import software.netcore.radman.buisness.service.dto.LoadingResult;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupFilter;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserFilter;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;
import software.netcore.radman.support.IntegrationTest;
import software.netcore.radman.ui.support.Filter;

import java.util.List;

import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RadiusUserServiceTest extends IntegrationTest {

    private static final Pageable BY_ID = PageRequest.of(0, 20, Sort.Direction.ASC, "id");

    @Autowired
    private RadiusUserService service;

    // users

    @Test
    void userIsCreatedAndUpdated() throws NotFoundException {
        RadiusUserDto created = service.createRadiusUser(user("john", "first"));
        assertThat(created.getId()).isNotNull();
        assertThat(userRows()).containsExactly("john first");

        created.setUsername("johnny");
        created.setDescription("second");
        service.updateRadiusUser(created);
        assertThat(userRows()).containsExactly("johnny second");
    }

    @Test
    void secondUserWithTheSameNameIsRefused() {
        service.createRadiusUser(user("john", "first"));

        assertThatThrownBy(() -> service.createRadiusUser(user("john", "second")))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(userRows()).containsExactly("john first");
    }

    @Test
    void deletingUserOnlyFromRadmanKeepsItsRadiusRows() {
        RadiusUserDto john = service.createRadiusUser(user("john", ""));
        insertRadiusRowsOfUser("john");

        service.deleteRadiusUser(john, false);

        assertThat(userRows()).isEmpty();
        assertThat(attributeRows("radcheck")).hasSize(1);
        assertThat(attributeRows("radreply")).hasSize(1);
        assertThat(membershipRows()).hasSize(1);
    }

    @Test
    void deletingUserFromRadiusRemovesItsAttributesAndMembershipsOnly() {
        RadiusUserDto john = service.createRadiusUser(user("john", ""));
        service.createRadiusUser(user("johnny", "stays"));
        insertRadiusRowsOfUser("john");
        insertRadiusRowsOfUser("john");
        insertRadiusRowsOfUser("johnny");
        radius.update("INSERT INTO radacct (acctuniqueid, username) VALUES ('1', 'john')");

        service.deleteRadiusUser(john, true);

        assertThat(userRows()).containsExactly("johnny stays");
        assertThat(attributeRows("radcheck")).containsExactly("johnny Cleartext-Password := secret");
        assertThat(attributeRows("radreply")).containsExactly("johnny Reply-Message = hello");
        assertThat(membershipRows()).containsExactly("johnny staff");
        assertThat(radius.queryForObject("SELECT COUNT(*) FROM radacct", Integer.class)).isEqualTo(1);
    }

    @Test
    void deletingUserThatIsAlreadyGoneFailsAndLeavesRadiusAlone() {
        RadiusUserDto john = service.createRadiusUser(user("john", ""));
        service.deleteRadiusUser(john, false);
        insertRadiusRowsOfUser("john");

        assertThatThrownBy(() -> service.deleteRadiusUser(john, true))
                .isInstanceOf(EmptyResultDataAccessException.class);
        assertThat(attributeRows("radcheck")).hasSize(1);
    }

    /** The list of another administrator can still show the old name, which may belong to a new user by now. */
    @Test
    void userThatWasRenamedInTheMeantimeIsNotDeletedFromRadius() throws NotFoundException {
        RadiusUserDto shown = service.createRadiusUser(user("john", ""));
        RadiusUserDto renamed = user("johnny", "");
        renamed.setId(shown.getId());
        service.updateRadiusUser(renamed);
        service.createRadiusUser(user("john", "new"));
        insertRadiusRowsOfUser("john");

        assertThatThrownBy(() -> service.deleteRadiusUser(shown, true))
                .isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(userRows()).containsExactlyInAnyOrder("johnny ", "john new");
        assertThat(attributeRows("radcheck")).hasSize(1);
        assertThat(attributeRows("radreply")).hasSize(1);
        assertThat(membershipRows()).hasSize(1);
    }

    @Test
    void loadingUsersImportsNewNamesFromCheckAndReplyRows() {
        service.createRadiusUser(user("known", "kept"));
        insertRadCheck("known", "Cleartext-Password", ":=", "a");
        insertRadCheck("both", "Cleartext-Password", ":=", "a");
        insertRadCheck("both", "Expiration", ":=", "a");
        insertRadReply("both", "Reply-Message", "=", "a");
        insertRadReply("onlyreply", "Reply-Message", "=", "a");

        assertResult(service.loadRadiusUsersFromRadiusDB(), 2, 1, 0);
        assertThat(userNames()).containsExactlyInAnyOrder("both", "known", "onlyreply");
        assertThat(radman.queryForObject("SELECT description FROM radius_user WHERE username = 'known'", String.class))
                .isEqualTo("kept");

        assertResult(service.loadRadiusUsersFromRadiusDB(), 0, 3, 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"john_doe", "john%"})
    void loadingUsersTakesSqlWildcardsInNamesLiterally(String name) {
        service.createRadiusUser(user("johnXdoe", ""));
        insertRadCheck(name, "Cleartext-Password", ":=", "a");

        assertResult(service.loadRadiusUsersFromRadiusDB(), 1, 0, 0);
        assertResult(service.loadRadiusUsersFromRadiusDB(), 0, 1, 0);
        assertThat(userNames()).containsExactlyInAnyOrder("johnXdoe", name);
    }

    @Test
    void userSearchLooksOnlyInTheSelectedFields() {
        service.createRadiusUser(user("alpha", "first"));
        service.createRadiusUser(user("beta", "after alpha"));
        service.createRadiusUser(user("gamma", "last"));

        assertThat(usernames(new RadiusUserFilter("alph", true, false))).containsExactly("alpha");
        assertThat(usernames(new RadiusUserFilter("alph", false, true))).containsExactly("beta");
        assertThat(usernames(new RadiusUserFilter("alph", true, true))).containsExactly("alpha", "beta");
        assertThat(usernames(new RadiusUserFilter(null, true, true))).containsExactly("alpha", "beta", "gamma");
        assertThat(usernames(new RadiusUserFilter("", true, true))).containsExactly("alpha", "beta", "gamma");
        assertThat(service.countRadiusUsers(new RadiusUserFilter("alph", true, true))).isEqualTo(2);
        assertThat(service.countRadiusUsers(new RadiusUserFilter(null, true, true))).isEqualTo(3);
    }

    @Test
    void userSearchTakesSqlWildcardsLiterally() {
        service.createRadiusUser(user("a_c", ""));
        service.createRadiusUser(user("abc", ""));

        assertThat(usernames(new RadiusUserFilter("a_", true, false))).containsExactly("a_c");
        assertThat(usernames(new RadiusUserFilter("%", true, false))).isEmpty();
    }

    @Test
    void usersArePaged() {
        for (String name : new String[]{"u1", "u2", "u3"}) {
            service.createRadiusUser(user(name, ""));
        }
        RadiusUserFilter all = new RadiusUserFilter(true, true);

        assertThat(service.pageRadiusUsers(all, PageRequest.of(1, 2, Sort.Direction.ASC, "username")))
                .extracting(RadiusUserDto::getUsername).containsExactly("u3");
        assertThat(service.pageRadiusUsers(all, PageRequest.of(0, 2, Sort.Direction.DESC, "username")))
                .extracting(RadiusUserDto::getUsername).containsExactly("u3", "u2");
    }

    // groups

    @Test
    void groupIsCreatedAndUpdated() throws NotFoundException {
        RadiusGroupDto created = service.createRadiusUsersGroup(group("staff", "first"));
        assertThat(created.getId()).isNotNull();
        assertThat(groupRows()).containsExactly("staff first");

        created.setName("crew");
        created.setDescription("second");
        service.updateRadiusUsersGroup(created);
        assertThat(groupRows()).containsExactly("crew second");
    }

    @Test
    void secondGroupWithTheSameNameIsRefused() {
        service.createRadiusUsersGroup(group("staff", "first"));

        assertThatThrownBy(() -> service.createRadiusUsersGroup(group("staff", "second")))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(groupRows()).containsExactly("staff first");
    }

    @Test
    void deletingGroupOnlyFromRadmanKeepsItsRadiusRows() {
        RadiusGroupDto staff = service.createRadiusUsersGroup(group("staff", ""));
        insertRadiusRowsOfGroup("staff");

        service.deleteRadiusUsersGroup(staff, false);

        assertThat(groupRows()).isEmpty();
        assertThat(attributeRows("radgroupcheck")).hasSize(1);
        assertThat(attributeRows("radgroupreply")).hasSize(1);
        assertThat(membershipRows()).hasSize(1);
    }

    @Test
    void deletingGroupFromRadiusRemovesItsAttributesAndMembershipsOnly() {
        RadiusGroupDto staff = service.createRadiusUsersGroup(group("staff", ""));
        service.createRadiusUsersGroup(group("guests", "stays"));
        insertRadiusRowsOfGroup("staff");
        insertRadiusRowsOfGroup("guests");

        service.deleteRadiusUsersGroup(staff, true);

        assertThat(groupRows()).containsExactly("guests stays");
        assertThat(attributeRows("radgroupcheck")).containsExactly("guests Simultaneous-Use := 1");
        assertThat(attributeRows("radgroupreply")).containsExactly("guests Session-Timeout = 60");
        assertThat(membershipRows()).containsExactly("john guests");
    }

    @Test
    void groupThatWasRenamedInTheMeantimeIsNotDeletedFromRadius() throws NotFoundException {
        RadiusGroupDto shown = service.createRadiusUsersGroup(group("staff", ""));
        RadiusGroupDto renamed = group("employees", "");
        renamed.setId(shown.getId());
        service.updateRadiusUsersGroup(renamed);
        service.createRadiusUsersGroup(group("staff", "new"));
        insertRadiusRowsOfGroup("staff");

        assertThatThrownBy(() -> service.deleteRadiusUsersGroup(shown, true))
                .isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(groupRows()).containsExactlyInAnyOrder("employees ", "staff new");
        assertThat(attributeRows("radgroupcheck")).hasSize(1);
        assertThat(attributeRows("radgroupreply")).hasSize(1);
        assertThat(membershipRows()).hasSize(1);
    }

    @Test
    void loadingGroupsImportsNewNamesFromCheckAndReplyRows() {
        service.createRadiusUsersGroup(group("known", ""));
        insertRadGroupCheck("known", "Simultaneous-Use", ":=", "1");
        insertRadGroupCheck("both", "Simultaneous-Use", ":=", "1");
        insertRadGroupReply("both", "Session-Timeout", "=", "1");
        insertRadGroupReply("onlyreply", "Session-Timeout", "=", "1");

        assertResult(service.loadRadiusGroupsFromRadiusDB(), 2, 1, 0);
        assertThat(radman.queryForList("SELECT name FROM radius_group ORDER BY name", String.class))
                .containsExactly("both", "known", "onlyreply");
    }

    @ParameterizedTest
    @ValueSource(strings = {"vpn_users", "vpn%"})
    void loadingGroupsTakesSqlWildcardsInNamesLiterally(String name) {
        service.createRadiusUsersGroup(group("vpnXusers", ""));
        insertRadGroupCheck(name, "Simultaneous-Use", ":=", "1");

        assertResult(service.loadRadiusGroupsFromRadiusDB(), 1, 0, 0);
        assertResult(service.loadRadiusGroupsFromRadiusDB(), 0, 1, 0);
        assertThat(radman.queryForList("SELECT name FROM radius_group", String.class))
                .containsExactlyInAnyOrder("vpnXusers", name);
    }

    @Test
    void groupSearchLooksOnlyInTheSelectedFields() {
        service.createRadiusUsersGroup(group("alpha", "first"));
        service.createRadiusUsersGroup(group("beta", "after alpha"));
        service.createRadiusUsersGroup(group("gamma", "last"));

        assertThat(groupNames(new RadiusGroupFilter("alph", true, false))).containsExactly("alpha");
        assertThat(groupNames(new RadiusGroupFilter("alph", false, true))).containsExactly("beta");
        assertThat(groupNames(new RadiusGroupFilter("alph", true, true))).containsExactly("alpha", "beta");
        assertThat(groupNames(new RadiusGroupFilter(null, true, true))).containsExactly("alpha", "beta", "gamma");
        assertThat(service.countRadiusUsersGroup(new RadiusGroupFilter("alph", true, true))).isEqualTo(2);
    }

    // memberships

    @Test
    void userIsAddedToGroupAndRemoved() throws DuplicityException {
        RadiusUserToGroupDto created = service.addRadiusUserToGroup(membership("john", "staff"));
        service.addRadiusUserToGroup(membership("john", "guests"));
        service.addRadiusUserToGroup(membership("jane", "staff"));
        assertThat(created.getId()).isNotNull();
        assertThat(membershipRows()).containsExactly("john staff", "john guests", "jane staff");

        service.removeRadiusUsersFromGroups(singletonList(created));
        assertThat(membershipRows()).containsExactly("john guests", "jane staff");
    }

    @Test
    void severalMembershipsAreRemovedTogether() throws DuplicityException {
        RadiusUserToGroupDto first = service.addRadiusUserToGroup(membership("john", "staff"));
        service.addRadiusUserToGroup(membership("john", "guests"));
        RadiusUserToGroupDto last = service.addRadiusUserToGroup(membership("jane", "staff"));

        service.removeRadiusUsersFromGroups(asList(first, last));

        assertThat(membershipRows()).containsExactly("john guests");
    }

    @Test
    void membershipThatIsAlreadyGoneDoesNotStopTheRemovalOfTheOthers() throws DuplicityException {
        RadiusUserToGroupDto gone = service.addRadiusUserToGroup(membership("john", "staff"));
        RadiusUserToGroupDto other = service.addRadiusUserToGroup(membership("jane", "staff"));
        service.removeRadiusUsersFromGroups(singletonList(gone));

        service.removeRadiusUsersFromGroups(asList(gone, other));

        assertThat(membershipRows()).isEmpty();
    }

    /** A real failure: a foreign key of a table that only exists here protects the last membership. */
    @Test
    void noMembershipIsRemovedIfOneCannotBe() throws DuplicityException {
        RadiusUserToGroupDto first = service.addRadiusUserToGroup(membership("john", "staff"));
        RadiusUserToGroupDto kept = service.addRadiusUserToGroup(membership("jane", "staff"));
        radius.execute("CREATE TABLE protection (id INT REFERENCES radusergroup (id))");
        try {
            radius.update("INSERT INTO protection VALUES (?)", kept.getId());

            assertThatThrownBy(() -> service.removeRadiusUsersFromGroups(asList(first, kept)))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            radius.execute("DROP TABLE protection");
        }

        assertThat(membershipRows()).containsExactly("john staff", "jane staff");
    }

    @Test
    void addingUserToTheSameGroupTwiceIsRefused() throws DuplicityException {
        service.addRadiusUserToGroup(membership("john", "staff"));

        assertThatThrownBy(() -> service.addRadiusUserToGroup(membership("john", "staff")))
                .isInstanceOf(DuplicityException.class)
                .hasMessage("User already in the group");
        assertThat(membershipRows()).containsExactly("john staff");
    }

    @Test
    void duplicateMembershipCheckTakesSqlWildcardsInNamesLiterally() throws DuplicityException {
        service.addRadiusUserToGroup(membership("userX1", "vpnXusers"));

        service.addRadiusUserToGroup(membership("user_1", "vpnXusers"));
        service.addRadiusUserToGroup(membership("userX1", "vpn_users"));
        service.addRadiusUserToGroup(membership("%", "%"));

        assertThat(membershipRows()).containsExactly(
                "userX1 vpnXusers", "user_1 vpnXusers", "userX1 vpn_users", "% %");
        assertThatThrownBy(() -> service.addRadiusUserToGroup(membership("user_1", "vpnXusers")))
                .isInstanceOf(DuplicityException.class);
    }

    @Test
    void membershipListTakesSqlWildcardsInNamesLiterally() {
        service.createRadiusUser(user("userX1", ""));
        service.createRadiusUsersGroup(group("vpnXusers", ""));
        insertRadUserGroup("user_1", "vpnXusers");
        insertRadUserGroup("userX1", "vpn%");

        assertThat(service.pageRadiusUserToGroupRecords(new Filter(), BY_ID))
                .extracting(m -> m.isUserInRadman() + " " + m.isGroupInRadman())
                .containsExactly("false true", "true false");
    }

    @Test
    void membershipListShowsWhetherRadmanKnowsTheUserAndTheGroup() {
        service.createRadiusUser(user("john", ""));
        service.createRadiusUsersGroup(group("staff", ""));
        insertRadUserGroup("john", "staff");
        insertRadUserGroup("stranger", "staff");
        insertRadUserGroup("john", "unknown");

        assertThat(service.pageRadiusUserToGroupRecords(new Filter(), BY_ID))
                .extracting(m -> m.getUsername() + " " + m.isUserInRadman() + ", "
                        + m.getGroupName() + " " + m.isGroupInRadman())
                .containsExactly("john true, staff true", "stranger false, staff true", "john true, unknown false");
    }

    @Test
    void membershipSearchLooksInUserAndGroupNames() {
        insertRadUserGroup("alpha", "one");
        insertRadUserGroup("beta", "alphas");
        insertRadUserGroup("gamma", "two");

        assertThat(service.pageRadiusUserToGroupRecords(new Filter("alph"), BY_ID))
                .extracting(RadiusUserToGroupDto::getUsername).containsExactly("alpha", "beta");
        assertThat(service.countRadiusUserToGroupRecords(new Filter("alph"))).isEqualTo(2);
        assertThat(service.countRadiusUserToGroupRecords(new Filter())).isEqualTo(3);
    }

    private void insertRadiusRowsOfUser(String username) {
        insertRadCheck(username, "Cleartext-Password", ":=", "secret");
        insertRadReply(username, "Reply-Message", "=", "hello");
        insertRadUserGroup(username, "staff");
    }

    private void insertRadiusRowsOfGroup(String groupName) {
        insertRadGroupCheck(groupName, "Simultaneous-Use", ":=", "1");
        insertRadGroupReply(groupName, "Session-Timeout", "=", "60");
        insertRadUserGroup("john", groupName);
    }

    private List<String> userRows() {
        return radman.queryForList("SELECT username || ' ' || description FROM radius_user ORDER BY id", String.class);
    }

    private List<String> userNames() {
        return radman.queryForList("SELECT username FROM radius_user", String.class);
    }

    private List<String> groupRows() {
        return radman.queryForList("SELECT name || ' ' || description FROM radius_group ORDER BY id", String.class);
    }

    private List<String> usernames(RadiusUserFilter filter) {
        return service.pageRadiusUsers(filter, BY_ID).map(RadiusUserDto::getUsername).getContent();
    }

    private List<String> groupNames(RadiusGroupFilter filter) {
        return service.pageRadiusUsersGroup(filter, BY_ID).map(RadiusGroupDto::getName).getContent();
    }

    private static void assertResult(LoadingResult result, int loaded, int duplicate, int errored) {
        assertThat(result.getLoaded()).as("loaded").isEqualTo(loaded);
        assertThat(result.getDuplicate()).as("duplicate").isEqualTo(duplicate);
        assertThat(result.getErrored()).as("errored").isEqualTo(errored);
    }

    private static RadiusUserDto user(String username, String description) {
        RadiusUserDto user = new RadiusUserDto();
        user.setUsername(username);
        user.setDescription(description);
        return user;
    }

    private static RadiusGroupDto group(String name, String description) {
        RadiusGroupDto group = new RadiusGroupDto();
        group.setName(name);
        group.setDescription(description);
        return group;
    }

    private static RadiusUserToGroupDto membership(String username, String groupName) {
        RadiusUserToGroupDto membership = new RadiusUserToGroupDto();
        membership.setUsername(username);
        membership.setGroupName(groupName);
        return membership;
    }

}
