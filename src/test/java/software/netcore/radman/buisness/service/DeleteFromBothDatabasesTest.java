package software.netcore.radman.buisness.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Deleting with "Remove from Radius" changes two databases. If any part fails, nothing may be deleted. The failure is a
 * real one: a foreign key of a table that only exists here protects one row.
 */
class DeleteFromBothDatabasesTest extends IntegrationTest {

    private static final String NAME = "same-name";

    /** The four operations, with the Radius table that each empties first and last. */
    enum Operation {
        USER("radius_user", "radcheck", "radusergroup"),
        GROUP("radius_group", "radgroupcheck", "radusergroup"),
        AUTHENTICATION_ATTRIBUTE("radcheck_attribute", "radcheck", "radgroupcheck"),
        AUTHORIZATION_ATTRIBUTE("radreply_attribute", "radreply", "radgroupreply");

        final String radmanTable;
        final String firstRadiusTable;
        final String lastRadiusTable;

        Operation(String radmanTable, String firstRadiusTable, String lastRadiusTable) {
            this.radmanTable = radmanTable;
            this.firstRadiusTable = firstRadiusTable;
            this.lastRadiusTable = lastRadiusTable;
        }
    }

    @Autowired
    private RadiusUserService radiusUserService;

    @Autowired
    private AttributeService attributeService;

    /** Every table holds one row that belongs to the user, the group and the attributes called {@link #NAME}. */
    @BeforeEach
    void insertRows() {
        radman.update("INSERT INTO radius_user (username) VALUES (?)", NAME);
        radman.update("INSERT INTO radius_group (name) VALUES (?)", NAME);
        radman.update("INSERT INTO radcheck_attribute (name, sensitive_data) VALUES (?, FALSE)", NAME);
        radman.update("INSERT INTO radreply_attribute (name, sensitive_data) VALUES (?, FALSE)", NAME);
        insertRadCheck(NAME, NAME, ":=", "a");
        insertRadReply(NAME, NAME, ":=", "a");
        insertRadGroupCheck(NAME, NAME, ":=", "a");
        insertRadGroupReply(NAME, NAME, ":=", "a");
        insertRadUserGroup(NAME, NAME);
    }

    @AfterEach
    void removeProtection() {
        radman.execute("DROP TABLE protection IF EXISTS");
        radius.execute("DROP TABLE protection IF EXISTS");
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void nothingIsDeletedIfTheFirstRadiusTableFails(Operation operation) {
        protectRows(radius, operation.firstRadiusTable);

        assertFailsAndDeletesNothing(operation);
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void nothingIsDeletedIfTheLastRadiusTableFails(Operation operation) {
        protectRows(radius, operation.lastRadiusTable);

        assertFailsAndDeletesNothing(operation);
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void nothingIsDeletedIfRadmanFails(Operation operation) {
        protectRows(radman, operation.radmanTable);

        assertFailsAndDeletesNothing(operation);
    }

    private void assertFailsAndDeletesNothing(Operation operation) {
        assertThrows(RuntimeException.class, delete(operation));

        for (String table : new String[]{"radius_user", "radius_group", "radcheck_attribute", "radreply_attribute"}) {
            assertThat(countRows(radman, table)).as("rows of " + table).isEqualTo(1);
        }
        for (String table : new String[]{"radcheck", "radreply", "radgroupcheck", "radgroupreply", "radusergroup"}) {
            assertThat(countRows(radius, table)).as("rows of " + table).isEqualTo(1);
        }
    }

    private Executable delete(Operation operation) {
        Long id = radman.queryForObject("SELECT id FROM " + operation.radmanTable, Long.class);
        switch (operation) {
            case USER:
                RadiusUserDto user = new RadiusUserDto();
                user.setId(id);
                user.setUsername(NAME);
                return () -> radiusUserService.deleteRadiusUser(user, true);
            case GROUP:
                RadiusGroupDto group = new RadiusGroupDto();
                group.setId(id);
                group.setName(NAME);
                return () -> radiusUserService.deleteRadiusUsersGroup(group, true);
            case AUTHENTICATION_ATTRIBUTE:
                AuthenticationAttributeDto authentication = new AuthenticationAttributeDto();
                authentication.setId(id);
                authentication.setName(NAME);
                return () -> attributeService.deleteAuthenticationAttribute(authentication, true);
            case AUTHORIZATION_ATTRIBUTE:
                AuthorizationAttributeDto authorization = new AuthorizationAttributeDto();
                authorization.setId(id);
                authorization.setName(NAME);
                return () -> attributeService.deleteAuthorizationAttribute(authorization, true);
            default:
                throw new IllegalArgumentException(operation.name());
        }
    }

    private static void protectRows(JdbcTemplate database, String table) {
        String idType = table.contains("_") ? "BIGINT" : "INTEGER";
        database.execute("CREATE TABLE protection (id " + idType + " REFERENCES " + table + " (id))");
        database.update("INSERT INTO protection SELECT id FROM " + table);
    }

    private static int countRows(JdbcTemplate database, String table) {
        return database.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

}
