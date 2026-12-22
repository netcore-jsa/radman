package software.netcore.radman.buisness.service.entity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.auth.dto.RadiusOp;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;
import software.netcore.radman.support.IntegrationTest;

import javax.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Saves what the "Add" wizard collects. The five paths of the wizard come first, then everything that must prevent a
 * save.
 */
class EntityCreationServiceTest extends IntegrationTest {

    private static final List<String> RADMAN_TABLES = asList(
            "radius_user", "radius_group", "radcheck_attribute", "radreply_attribute");
    private static final List<String> RADIUS_TABLES = asList(
            "nas", "radhuntgroup", "radusergroup", "radcheck", "radreply", "radgroupcheck", "radgroupreply");

    private static final String CHANGE_IT_ON_AUTH_PAGE = "Finish without it, then change it on the Auth (AA) page.";

    @Autowired
    private EntityCreationService service;

    @BeforeEach
    void logInAsAdministrator() {
        logInAs("ADMIN");
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    private static void logInAs(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "somebody", null, AuthorityUtils.createAuthorityList(role)));
    }

    // --- the five paths

    @Test
    void createsANasWithAllValues() throws DuplicityException {
        NewEntityDto entity = new NewEntityDto();
        entity.setNas(nas("10.0.0.1"));
        entity.getNas().setShortName("core");
        entity.getNas().setType("cisco");
        entity.getNas().setPorts(1812);
        entity.getNas().setServer("virtual1");
        entity.getNas().setCommunity("public");
        entity.getNas().setDescription("main hall");

        service.create(entity);

        assertThat(radius.queryForObject("SELECT CONCAT(nasname, '|', shortname, '|', type, '|', ports, '|', secret, '|',"
                + " server, '|', community, '|', description) FROM nas", String.class))
                .isEqualTo("10.0.0.1|core|cisco|1812|s3cret|virtual1|public|main hall");
        assertThat(rowCounts()).containsExactly("nas 1");
    }

    @Test
    void createsANasInAGroup() throws DuplicityException {
        NewEntityDto entity = new NewEntityDto();
        entity.setNas(nas("10.0.0.1"));
        entity.getNasGroups().add(nasGroup("routers", "10.0.0.1"));

        service.create(entity);

        assertThat(nasGroupRows()).containsExactly("routers 10.0.0.1");
        assertThat(rowCounts()).containsExactly("nas 1", "radhuntgroup 1");
    }

    @Test
    void createsANasGroupWithOneRecordPerNas() throws DuplicityException {
        NewEntityDto entity = new NewEntityDto();
        entity.getNasGroups().add(nasGroup("routers", "10.0.0.1"));
        entity.getNasGroups().add(nasGroup("routers", "10.0.0.2"));

        service.create(entity);

        assertThat(nasGroupRows()).containsExactly("routers 10.0.0.1", "routers 10.0.0.2");
        assertThat(rowCounts()).containsExactly("radhuntgroup 2");
    }

    @Test
    void createsAUserWithoutGroupsAndAttributes() throws DuplicityException {
        NewEntityDto entity = new NewEntityDto();
        entity.setUser(user("john"));
        entity.getUser().setDescription("a guest");

        service.create(entity);

        assertThat(radman.queryForObject("SELECT CONCAT(username, '|', description) FROM radius_user", String.class))
                .isEqualTo("john|a guest");
        assertThat(rowCounts()).containsExactly("radius_user 1");
    }

    @Test
    void createsAUserWithGroupsAndAttributes() throws DuplicityException {
        radman.update("INSERT INTO radius_group (name) VALUES ('staff')");
        NewEntityDto entity = new NewEntityDto();
        entity.setUser(user("john"));
        entity.getGroups().add(group("guests"));
        entity.getGroups().add(group("visitors"));
        entity.getMemberships().add(membership("john", "staff"));
        entity.getMemberships().add(membership("john", "guests"));
        entity.getMemberships().add(membership("john", "visitors"));
        entity.getAuthentications().add(authentication(AuthTarget.RADIUS_USER, "john", "Cleartext-Password", "a"));
        entity.getAuthentications().add(authentication(AuthTarget.RADIUS_USER, "john", "Calling-Station-Id", "b"));
        entity.getAuthorizations().add(authorization(AuthTarget.RADIUS_USER, "john", "Reply-Message", "c"));

        service.create(entity);

        assertThat(radman.queryForList("SELECT name FROM radius_group ORDER BY id", String.class))
                .containsExactly("staff", "guests", "visitors");
        assertThat(membershipRows()).containsExactly("john staff", "john guests", "john visitors");
        assertThat(attributeRows("radcheck"))
                .containsExactly("john Cleartext-Password := a", "john Calling-Station-Id := b");
        assertThat(attributeRows("radreply")).containsExactly("john Reply-Message := c");
        assertThat(rowCounts()).containsExactly("radius_user 1", "radius_group 3", "radusergroup 3", "radcheck 2",
                "radreply 1");
    }

    @Test
    void createsAUserGroupWithUsers() throws DuplicityException {
        NewEntityDto entity = new NewEntityDto();
        entity.getGroups().add(group("staff"));
        entity.getMemberships().add(membership("john", "staff"));
        entity.getMemberships().add(membership("jane", "staff"));

        service.create(entity);

        assertThat(membershipRows()).containsExactly("john staff", "jane staff");
        assertThat(rowCounts()).containsExactly("radius_group 1", "radusergroup 2");
    }

    @Test
    void createsAnAuthenticationAttributeAndAssignsIt() throws DuplicityException {
        NewEntityDto entity = new NewEntityDto();
        entity.setAttribute(attribute(new AuthenticationAttributeDto(), "Cleartext-Password"));
        entity.getAttribute().setSensitiveData(true);
        entity.getAuthentications().add(authentication(AuthTarget.RADIUS_USER, "john", "Cleartext-Password", "a"));
        entity.getAuthentications().add(authentication(AuthTarget.RADIUS_GROUP, "staff", "Cleartext-Password", "b"));

        service.create(entity);

        assertThat(radman.queryForObject("SELECT sensitive_data FROM radcheck_attribute", Boolean.class)).isTrue();
        assertThat(attributeRows("radcheck")).containsExactly("john Cleartext-Password := a");
        assertThat(attributeRows("radgroupcheck")).containsExactly("staff Cleartext-Password := b");
        assertThat(rowCounts()).containsExactly("radcheck_attribute 1", "radcheck 1", "radgroupcheck 1");
    }

    @Test
    void createsAnAuthorizationAttributeAndAssignsIt() throws DuplicityException {
        NewEntityDto entity = new NewEntityDto();
        entity.setAttribute(attribute(new AuthorizationAttributeDto(), "Reply-Message"));
        entity.getAuthorizations().add(authorization(AuthTarget.RADIUS_USER, "john", "Reply-Message", "a"));
        entity.getAuthorizations().add(authorization(AuthTarget.RADIUS_GROUP, "staff", "Reply-Message", "b"));

        service.create(entity);

        assertThat(attributeRows("radreply")).containsExactly("john Reply-Message := a");
        assertThat(attributeRows("radgroupreply")).containsExactly("staff Reply-Message := b");
        assertThat(rowCounts()).containsExactly("radreply_attribute 1", "radreply 1", "radgroupreply 1");
    }

    // --- all or nothing

    static Stream<String> tables() {
        return Stream.concat(RADMAN_TABLES.stream(), RADIUS_TABLES.stream());
    }

    /**
     * The entity writes to every table of both databases (one of the two attribute tables), and one of them refuses.
     */
    @ParameterizedTest
    @MethodSource("tables")
    void nothingIsSavedIfOneTableFails(String table) {
        JdbcTemplate database = databaseOf(table);
        NewEntityDto entity = everything(table.equals("radreply_attribute")
                ? new AuthorizationAttributeDto() : new AuthenticationAttributeDto());
        database.execute("ALTER TABLE " + table + " ADD CONSTRAINT refuse_all CHECK (id < 0)");
        try {
            assertThatThrownBy(() -> service.create(entity)).isInstanceOf(RuntimeException.class);
        } finally {
            database.execute("ALTER TABLE " + table + " DROP CONSTRAINT refuse_all");
        }

        assertThat(rowCounts()).isEmpty();
    }

    @Test
    void everythingIsSavedIfNoTableFails() throws DuplicityException {
        service.create(everything(new AuthenticationAttributeDto()));

        assertThat(rowCounts()).containsExactly("radius_user 1", "radius_group 1", "radcheck_attribute 1", "nas 1",
                "radhuntgroup 1", "radusergroup 1", "radcheck 1", "radreply 1", "radgroupcheck 1", "radgroupreply 1");
    }

    /**
     * The dialogs do not limit the length of a value, so the database is the first to refuse it.
     */
    @Test
    void aValueThatTheRadiusDatabaseRefusesLeavesNothingInRadman() {
        NewEntityDto entity = new NewEntityDto();
        entity.setUser(user("john"));
        entity.getAuthentications().add(authentication(AuthTarget.RADIUS_USER, "john", "Cleartext-Password",
                new String(new char[254]).replace('\0', 'x')));

        assertThatThrownBy(() -> service.create(entity)).isInstanceOf(RuntimeException.class);

        assertThat(rowCounts()).isEmpty();
    }

    // --- duplicates

    static Stream<String> duplicates() {
        return Stream.of(
                "INSERT INTO nas (nasname, secret) VALUES ('10.0.0.1', 'x')"
                        + "->NAS with the same name already exist.",
                "INSERT INTO radius_user (username) VALUES ('john')"
                        + "->User with the same username already exist.",
                "INSERT INTO radius_group (name) VALUES ('staff')"
                        + "->Group with the same name already exist.",
                "INSERT INTO radcheck_attribute (name, sensitive_data) VALUES ('Class', FALSE)"
                        + "->Attribute with the same name already exist.",
                "INSERT INTO radusergroup (username, groupname) VALUES ('john', 'staff')"
                        + "->User already in the group",
                "INSERT INTO radhuntgroup (groupname, nasipaddress) VALUES ('routers', '10.0.0.1')"
                        + "->NAS 10.0.0.1 already in the group",
                "INSERT INTO radhuntgroup (groupname, nasipaddress, nasportid) VALUES ('routers', '10.0.0.1', '')"
                        + "->NAS 10.0.0.1 already in the group",
                "INSERT INTO radcheck (username, attribute, op, value) VALUES ('john', 'Class', ':=', 'old')"
                        + "->User john already has a value for Class in Radius. " + CHANGE_IT_ON_AUTH_PAGE,
                "INSERT INTO radgroupcheck (groupname, attribute, op, value) VALUES ('staff', 'Class', ':=', 'old')"
                        + "->Group staff already has a value for Class in Radius. " + CHANGE_IT_ON_AUTH_PAGE,
                "INSERT INTO radreply (username, attribute, op, value) VALUES ('john', 'Reply-Message', '=', 'old')"
                        + "->User john already has a value for Reply-Message in Radius. " + CHANGE_IT_ON_AUTH_PAGE,
                "INSERT INTO radgroupreply (groupname, attribute, op, value) VALUES ('staff', 'Reply-Message', '=',"
                        + " 'old')"
                        + "->Group staff already has a value for Reply-Message in Radius. " + CHANGE_IT_ON_AUTH_PAGE);
    }

    @ParameterizedTest
    @MethodSource("duplicates")
    void nothingIsSavedIfAPartOfItExists(String statementAndMessage) {
        String statement = statementAndMessage.split("->")[0];
        (statement.contains("radius_") || statement.contains("_attribute") ? radman : radius).update(statement);
        List<String> before = rowCounts();

        assertThatThrownBy(() -> service.create(everything(new AuthenticationAttributeDto())))
                .isInstanceOf(DuplicityException.class).hasMessage(statementAndMessage.split("->")[1]);

        assertThat(rowCounts()).isEqualTo(before);
    }

    @Test
    void existingAuthorizationAttributeIsADuplicate() {
        radman.update("INSERT INTO radreply_attribute (name, sensitive_data) VALUES ('Class', FALSE)");

        assertThatThrownBy(() -> service.create(everything(new AuthorizationAttributeDto())))
                .isInstanceOf(DuplicityException.class).hasMessage("Attribute with the same name already exist.");

        assertThat(rowCounts()).containsExactly("radreply_attribute 1");
    }

    @Test
    void anAttributeMayExistWithTheOtherType() throws DuplicityException {
        radman.update("INSERT INTO radreply_attribute (name, sensitive_data) VALUES ('Class', FALSE)");
        NewEntityDto entity = new NewEntityDto();
        entity.setAttribute(attribute(new AuthenticationAttributeDto(), "Class"));

        service.create(entity);

        assertThat(rowCounts()).containsExactly("radcheck_attribute 1", "radreply_attribute 1");
    }

    @Test
    void nothingIsSavedIfTheInputRepeatsItself() {
        assertDuplicate("Group with the same name already exist.", entity -> entity.getGroups().add(group("staff")));
        assertDuplicate("User already in the group",
                entity -> entity.getMemberships().add(membership("john", "staff")));
        assertDuplicate("Attribute already assigned", entity -> entity.getAuthentications()
                .add(authentication(AuthTarget.RADIUS_USER, "john", "Class", "other")));
        assertDuplicate("Attribute already assigned", entity -> entity.getAuthorizations()
                .add(authorization(AuthTarget.RADIUS_USER, "john", "Reply-Message", "other")));
        assertDuplicate("Attribute already assigned", entity -> entity.getAuthorizations()
                .add(authorization(AuthTarget.RADIUS_USER, "john", "reply-message", "other")));
        assertDuplicate("NAS 10.0.0.1 already in the group",
                entity -> entity.getNasGroups().add(nasGroup("routers", "10.0.0.1")));
    }

    private void assertDuplicate(String message, Consumer<NewEntityDto> repetition) {
        NewEntityDto entity = everything(new AuthenticationAttributeDto());
        repetition.accept(entity);

        assertThatThrownBy(() -> service.create(entity)).isInstanceOf(DuplicityException.class).hasMessage(message);

        assertThat(rowCounts()).isEmpty();
    }

    @Test
    void anExistingNasGroupGetsAnotherNas() throws DuplicityException {
        radius.update("INSERT INTO radhuntgroup (groupname, nasipaddress) VALUES ('routers', '10.0.0.1')");
        radius.update("INSERT INTO radhuntgroup (groupname, nasipaddress) VALUES ('switches', '10.0.0.2')");
        NewEntityDto entity = new NewEntityDto();
        entity.getNasGroups().add(nasGroup("routers", "10.0.0.2"));

        service.create(entity);

        assertThat(nasGroupRows()).containsExactly("routers 10.0.0.1", "switches 10.0.0.2", "routers 10.0.0.2");
    }

    @Test
    void aRecordForOnePortOfTheNasIsNoDuplicate() throws DuplicityException {
        radius.update("INSERT INTO radhuntgroup (groupname, nasipaddress, nasportid)"
                + " VALUES ('routers', '10.0.0.1', '7')");
        NewEntityDto entity = new NewEntityDto();
        entity.getNasGroups().add(nasGroup("routers", "10.0.0.1"));

        service.create(entity);

        assertThat(nasGroupRows()).containsExactly("routers 10.0.0.1", "routers 10.0.0.1");
    }

    /**
     * The same attribute in another table or of somebody else, and other attributes of the same user or group.
     */
    @Test
    void otherValuesInRadiusStayAndAreNoObstacle() throws DuplicityException {
        insertRadCheck("john", "Cleartext-Password", ":=", "old");
        insertRadCheck("jane", "Class", ":=", "old");
        insertRadReply("john", "Class", "=", "old");
        insertRadGroupCheck("john", "Class", ":=", "old");
        insertRadGroupReply("staff", "Class", "=", "old");

        service.create(everything(new AuthenticationAttributeDto()));

        assertThat(attributeRows("radcheck"))
                .containsExactly("john Cleartext-Password := old", "jane Class := old", "john Class := a");
        assertThat(attributeRows("radreply")).containsExactly("john Class = old", "john Reply-Message := c");
        assertThat(attributeRows("radgroupcheck")).containsExactly("john Class := old", "staff Class := b");
        assertThat(attributeRows("radgroupreply")).containsExactly("staff Class = old", "staff Reply-Message := d");
    }

    /**
     * Whether "John" is "john" is up to the database. MySQL says yes, and the in-memory database only if it is told so.
     */
    @Test
    void namesAreComparedByTheDatabase() {
        boolean inMemory = radius.execute((ConnectionCallback<String>) connection ->
                connection.getMetaData().getDatabaseProductName()).startsWith("HSQL");
        if (inMemory) {
            radius.execute("SET DATABASE COLLATION SQL_TEXT_UCC");
        }
        try {
            radius.update("INSERT INTO radhuntgroup (groupname, nasipaddress) VALUES ('Routers', '10.0.0.1')");
            assertRefused("NAS 10.0.0.1 already in the group");
            radius.update("DELETE FROM radhuntgroup");
            insertRadUserGroup("John", "STAFF");
            assertRefused("User already in the group");
            radius.update("DELETE FROM radusergroup");
            insertRadCheck("JOHN", "class", ":=", "old");
            assertRefused("User john already has a value for Class in Radius. " + CHANGE_IT_ON_AUTH_PAGE);
            radius.update("DELETE FROM radcheck");
            insertRadGroupReply("Staff", "reply-message", "=", "old");
            assertRefused("Group staff already has a value for Reply-Message in Radius. " + CHANGE_IT_ON_AUTH_PAGE);
        } finally {
            if (inMemory) {
                radius.execute("SET DATABASE COLLATION SQL_TEXT");
            }
        }
    }

    private void assertRefused(String message) {
        List<String> before = rowCounts();

        assertThatThrownBy(() -> service.create(everything(new AuthenticationAttributeDto())))
                .isInstanceOf(DuplicityException.class).hasMessage(message);

        assertThat(rowCounts()).isEqualTo(before);
    }

    // --- validation

    @Test
    void nothingIsSavedIfAnyPartIsInvalid() {
        assertInvalid("Name is required", entity -> entity.getNas().setNasName(null));
        assertInvalid("Secret is required", entity -> entity.getNas().setSecret(""));
        assertInvalid("Group name is required", entity -> entity.getNasGroups().get(0).setGroupName(""));
        assertInvalid("IP address length can be maximally 15 characters",
                entity -> entity.getNasGroups().get(0).setNasIpAddress("nas.example.test"));
        assertInvalid("Username is required", entity -> entity.getUser().setUsername(null));
        assertInvalid("Name length cannot be less than 2 and more than 64 characters",
                entity -> entity.getGroups().get(0).setName("x"));
        assertInvalid("Username is required", entity -> entity.getMemberships().get(0).setUsername(""));
        assertInvalid("Attribute name length cannot be less than 2 and more than 64 characters",
                entity -> entity.getAttribute().setName("x"));
        assertInvalid("Operation is required", entity -> entity.getAuthentications().get(0).setOp(null));
        assertInvalid("Value is required", entity -> entity.getAuthorizations().get(0).setValue(""));
    }

    private void assertInvalid(String message, Consumer<NewEntityDto> mistake) {
        NewEntityDto entity = everything(new AuthenticationAttributeDto());
        mistake.accept(entity);

        assertThatThrownBy(() -> service.create(entity)).isInstanceOfSatisfying(ConstraintViolationException.class,
                e -> assertThat(e.getConstraintViolations()).extracting("message").containsExactly(message));

        assertThat(rowCounts()).isEmpty();
    }

    // --- role

    @Test
    void readOnlyUserCannotCreateAnything() {
        logInAs("READ_ONLY");

        assertThatThrownBy(() -> service.create(everything(new AuthenticationAttributeDto())))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(rowCounts()).isEmpty();
    }

    @Test
    void visitorCannotCreateAnything() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymous", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertRefused();

        SecurityContextHolder.clearContext();
        assertRefused();
    }

    private void assertRefused() {
        assertThatThrownBy(() -> service.create(everything(new AuthenticationAttributeDto())))
                .isInstanceOf(RuntimeException.class);

        assertThat(rowCounts()).isEmpty();
    }

    // --- helpers

    /** Something for every table, except for one of the two attribute tables. */
    private static NewEntityDto everything(AttributeDto attribute) {
        NewEntityDto entity = new NewEntityDto();
        entity.setNas(nas("10.0.0.1"));
        entity.getNasGroups().add(nasGroup("routers", "10.0.0.1"));
        entity.setUser(user("john"));
        entity.getGroups().add(group("staff"));
        entity.getMemberships().add(membership("john", "staff"));
        entity.setAttribute(attribute(attribute, "Class"));
        entity.getAuthentications().add(authentication(AuthTarget.RADIUS_USER, "john", "Class", "a"));
        entity.getAuthentications().add(authentication(AuthTarget.RADIUS_GROUP, "staff", "Class", "b"));
        entity.getAuthorizations().add(authorization(AuthTarget.RADIUS_USER, "john", "Reply-Message", "c"));
        entity.getAuthorizations().add(authorization(AuthTarget.RADIUS_GROUP, "staff", "Reply-Message", "d"));
        return entity;
    }

    private static NasDto nas(String name) {
        NasDto nas = new NasDto();
        nas.setNasName(name);
        nas.setSecret("s3cret");
        return nas;
    }

    private static NasGroupDto nasGroup(String name, String address) {
        NasGroupDto nasGroup = new NasGroupDto();
        nasGroup.setGroupName(name);
        nasGroup.setNasIpAddress(address);
        return nasGroup;
    }

    private static RadiusUserDto user(String username) {
        RadiusUserDto user = new RadiusUserDto();
        user.setUsername(username);
        return user;
    }

    private static RadiusGroupDto group(String name) {
        RadiusGroupDto group = new RadiusGroupDto();
        group.setName(name);
        return group;
    }

    private static RadiusUserToGroupDto membership(String username, String groupName) {
        RadiusUserToGroupDto membership = new RadiusUserToGroupDto();
        membership.setUsername(username);
        membership.setGroupName(groupName);
        return membership;
    }

    private static AttributeDto attribute(AttributeDto attribute, String name) {
        attribute.setName(name);
        return attribute;
    }

    private static AuthenticationDto authentication(AuthTarget target, String name, String attribute, String value) {
        return assignment(new AuthenticationDto(), target, name, attribute, value);
    }

    private static AuthorizationDto authorization(AuthTarget target, String name, String attribute, String value) {
        return assignment(new AuthorizationDto(), target, name, attribute, value);
    }

    private static <T extends AuthDto> T assignment(T assignment, AuthTarget target, String name, String attribute,
                                                    String value) {
        assignment.setAuthTarget(target);
        assignment.setName(name);
        assignment.setAttribute(attribute);
        assignment.setOp(RadiusOp.OP2);
        assignment.setValue(value);
        return assignment;
    }

    private List<String> nasGroupRows() {
        return radius.queryForList("SELECT CONCAT(groupname, ' ', nasipaddress) FROM radhuntgroup ORDER BY id",
                String.class);
    }

    private JdbcTemplate databaseOf(String table) {
        return RADMAN_TABLES.contains(table) ? radman : radius;
    }

    /** Every table of both databases that is not empty, with its number of rows. */
    private List<String> rowCounts() {
        List<String> counts = new ArrayList<>();
        tables().forEach(table -> {
            JdbcTemplate database = databaseOf(table);
            Integer count = database.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
            if (count > 0) {
                counts.add(table + " " + count);
            }
        });
        return counts;
    }

}
