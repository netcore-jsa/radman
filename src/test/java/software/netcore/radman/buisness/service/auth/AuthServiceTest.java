package software.netcore.radman.buisness.service.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthsDto;
import software.netcore.radman.buisness.service.auth.dto.RadiusOp;
import software.netcore.radman.support.IntegrationTest;
import software.netcore.radman.ui.support.Filter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

/**
 * The "Auth (AA)" screen. Authentication works on radcheck and radgroupcheck, authorization on radreply and
 * radgroupreply. The service implements the two halves separately, so every case is tested for both.
 */
class AuthServiceTest extends IntegrationTest {

    /** One character more than the column holds, which the dialog does not check. */
    private static final String TOO_LONG_VALUE = String.join("", Collections.nCopies(254, "x"));

    @Autowired
    private AuthService service;

    @Test
    void authenticationIsStoredForUserOrGroup() {
        service.createAuthentication(authentication(AuthTarget.RADIUS_USER, "john", "Password", RadiusOp.OP2, "a"));
        service.createAuthentication(authentication(AuthTarget.RADIUS_GROUP, "staff", "Password", RadiusOp.OP3, "b"));

        assertThat(attributeRows("radcheck")).containsExactly("john Password := a");
        assertThat(attributeRows("radgroupcheck")).containsExactly("staff Password == b");
        assertThat(attributeRows("radreply")).isEmpty();
        assertThat(attributeRows("radgroupreply")).isEmpty();
    }

    @Test
    void authorizationIsStoredForUserOrGroup() {
        service.createAuthorization(authorization(AuthTarget.RADIUS_USER, "john", "Message", RadiusOp.OP1, "a"));
        service.createAuthorization(authorization(AuthTarget.RADIUS_GROUP, "staff", "Message", RadiusOp.OP4, "b"));

        assertThat(attributeRows("radreply")).containsExactly("john Message = a");
        assertThat(attributeRows("radgroupreply")).containsExactly("staff Message += b");
        assertThat(attributeRows("radcheck")).isEmpty();
        assertThat(attributeRows("radgroupcheck")).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(RadiusOp.class)
    void everyOperatorIsStoredAsFreeRadiusWritesIt(RadiusOp op) {
        service.createAuthentication(authentication(AuthTarget.RADIUS_USER, "john", "Password", op, "a"));

        assertThat(attributeRows("radcheck")).containsExactly("john Password " + op.getValue() + " a");
        assertThat(op.getValue()).isIn("=", ":=", "==", "+=", "!=");
    }

    @Test
    void assigningAuthenticationAgainReplacesTheValueOfThatUserOrGroupOnly() {
        insertRadCheck("john", "Password", ":=", "old");
        insertRadCheck("john", "Expiration", ":=", "kept");
        insertRadCheck("jane", "Password", ":=", "kept");
        insertRadGroupCheck("staff", "Password", ":=", "old");
        insertRadGroupCheck("guests", "Password", ":=", "kept");

        service.createAuthentication(authentication(AuthTarget.RADIUS_USER, "john", "Password", RadiusOp.OP3, "new"));
        service.createAuthentication(authentication(AuthTarget.RADIUS_GROUP, "staff", "Password", RadiusOp.OP3, "new"));

        assertThat(attributeRows("radcheck")).containsExactly(
                "john Expiration := kept", "jane Password := kept", "john Password == new");
        assertThat(attributeRows("radgroupcheck")).containsExactly(
                "guests Password := kept", "staff Password == new");
    }

    @ParameterizedTest
    @EnumSource(AuthTarget.class)
    void clearingAnAuthenticationAttributeRemovesAllItsRowsOfThatUserOrGroupOnly(AuthTarget target) {
        insertRowsAroundTheClearedOnes();

        assertThat(service.countAuthentication(target, "jo_n", "Pass%")).isEqualTo(2);
        service.clearAuthentication(target, "jo_n", "Pass%");

        assertOnlyTheTwoRowsAreGone(target == AuthTarget.RADIUS_USER ? "radcheck" : "radgroupcheck");
    }

    @ParameterizedTest
    @EnumSource(AuthTarget.class)
    void clearingAnAuthorizationAttributeRemovesAllItsRowsOfThatUserOrGroupOnly(AuthTarget target) {
        insertRowsAroundTheClearedOnes();

        assertThat(service.countAuthorization(target, "jo_n", "Pass%")).isEqualTo(2);
        service.clearAuthorization(target, "jo_n", "Pass%");

        assertOnlyTheTwoRowsAreGone(target == AuthTarget.RADIUS_USER ? "radreply" : "radgroupreply");
    }

    /**
     * MySQL compares without case, while the grid shows "john" and "John" as two rows.
     */
    @ParameterizedTest
    @EnumSource(AuthTarget.class)
    void clearingKeepsRowsInAnotherCaseAlsoIfTheDatabaseIgnoresCase(AuthTarget target) {
        for (String[] row : new String[][]{{"john", "Password"}, {"John", "Password"}, {"john", "password"}}) {
            insertRadCheck(row[0], row[1], ":=", "a");
            insertRadGroupCheck(row[0], row[1], ":=", "a");
            insertRadReply(row[0], row[1], ":=", "a");
            insertRadGroupReply(row[0], row[1], ":=", "a");
        }
        radius.execute("SET DATABASE COLLATION SQL_TEXT_UCC");
        try {
            assertThat(service.countAuthentication(target, "john", "Password")).isEqualTo(1);
            assertThat(service.countAuthorization(target, "john", "Password")).isEqualTo(1);
            service.clearAuthentication(target, "john", "Password");
            service.clearAuthorization(target, "john", "Password");
        } finally {
            radius.execute("SET DATABASE COLLATION SQL_TEXT");
        }

        boolean user = target == AuthTarget.RADIUS_USER;
        for (String table : new String[]{user ? "radcheck" : "radgroupcheck", user ? "radreply" : "radgroupreply"}) {
            assertThat(attributeRows(table)).containsExactlyInAnyOrder("John Password := a", "john password := a");
        }
    }

    /**
     * In all four tables two rows to be cleared, and around them rows of other names and attributes. The name and the
     * attribute to clear contain characters that are wildcards in a pattern.
     */
    private void insertRowsAroundTheClearedOnes() {
        for (String[] row : new String[][]{{"jo_n", "Pass%"}, {"jo_n", "Pass%"}, {"john", "Pass%"},
                {"jo_n", "Password"}, {"jo_n", "Unknown"}}) {
            insertRadCheck(row[0], row[1], ":=", "a");
            insertRadGroupCheck(row[0], row[1], ":=", "a");
            insertRadReply(row[0], row[1], ":=", "a");
            insertRadGroupReply(row[0], row[1], ":=", "a");
        }
    }

    private void assertOnlyTheTwoRowsAreGone(String clearedTable) {
        for (String table : new String[]{"radcheck", "radgroupcheck", "radreply", "radgroupreply"}) {
            List<String> expected = new ArrayList<>(Arrays.asList(
                    "john Pass% := a", "jo_n Password := a", "jo_n Unknown := a"));
            if (!table.equals(clearedTable)) {
                expected.add("jo_n Pass% := a");
                expected.add("jo_n Pass% := a");
            }
            assertThat(attributeRows(table)).as(table).containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    @Test
    void assigningAuthorizationAgainReplacesTheValueOfThatUserOrGroupOnly() {
        insertRadReply("john", "Message", ":=", "old");
        insertRadReply("john", "Timeout", ":=", "kept");
        insertRadReply("jane", "Message", ":=", "kept");
        insertRadGroupReply("staff", "Message", ":=", "old");
        insertRadGroupReply("guests", "Message", ":=", "kept");

        service.createAuthorization(authorization(AuthTarget.RADIUS_USER, "john", "Message", RadiusOp.OP3, "new"));
        service.createAuthorization(authorization(AuthTarget.RADIUS_GROUP, "staff", "Message", RadiusOp.OP3, "new"));

        assertThat(attributeRows("radreply")).containsExactly(
                "john Timeout := kept", "jane Message := kept", "john Message == new");
        assertThat(attributeRows("radgroupreply")).containsExactly(
                "guests Message := kept", "staff Message == new");
    }

    @ParameterizedTest
    @EnumSource(AuthTarget.class)
    void failedAuthenticationAssignmentKeepsTheOldValue(AuthTarget target) {
        insertRadCheck("same", "Password", ":=", "old");
        insertRadGroupCheck("same", "Password", ":=", "old");

        assertThatThrownBy(() -> service.createAuthentication(
                authentication(target, "same", "Password", RadiusOp.OP2, TOO_LONG_VALUE)))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(attributeRows("radcheck")).containsExactly("same Password := old");
        assertThat(attributeRows("radgroupcheck")).containsExactly("same Password := old");
    }

    @ParameterizedTest
    @EnumSource(AuthTarget.class)
    void failedAuthorizationAssignmentKeepsTheOldValue(AuthTarget target) {
        insertRadReply("same", "Message", ":=", "old");
        insertRadGroupReply("same", "Message", ":=", "old");

        assertThatThrownBy(() -> service.createAuthorization(
                authorization(target, "same", "Message", RadiusOp.OP2, TOO_LONG_VALUE)))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(attributeRows("radreply")).containsExactly("same Message := old");
        assertThat(attributeRows("radgroupreply")).containsExactly("same Message := old");
    }

    /**
     * An administrator may have added such an index, as FreeRADIUS has none. The old row has to go before the new one
     * comes.
     */
    @ParameterizedTest
    @EnumSource(AuthTarget.class)
    void assigningAgainWorksWithUniqueIndexOnNameAndAttribute(AuthTarget target) {
        radius.execute("CREATE UNIQUE INDEX test_check ON radcheck (username, attribute)");
        radius.execute("CREATE UNIQUE INDEX test_group_check ON radgroupcheck (groupname, attribute)");
        radius.execute("CREATE UNIQUE INDEX test_reply ON radreply (username, attribute)");
        radius.execute("CREATE UNIQUE INDEX test_group_reply ON radgroupreply (groupname, attribute)");
        try {
            for (String value : new String[]{"old", "new"}) {
                service.createAuthentication(authentication(target, "same", "Name", RadiusOp.OP2, value));
                service.createAuthorization(authorization(target, "same", "Name", RadiusOp.OP2, value));
            }
        } finally {
            for (String index : new String[]{"test_check", "test_group_check", "test_reply", "test_group_reply"}) {
                radius.execute("DROP INDEX " + index);
            }
        }

        boolean user = target == AuthTarget.RADIUS_USER;
        assertThat(attributeRows(user ? "radcheck" : "radgroupcheck")).containsExactly("same Name := new");
        assertThat(attributeRows(user ? "radreply" : "radgroupreply")).containsExactly("same Name := new");
    }

    @Test
    void deletingAuthenticationRemovesTheAttributesOfThatUserOrGroup() {
        insertRadCheck("same", "Password", ":=", "a");
        insertRadCheck("same", "Expiration", ":=", "a");
        insertRadCheck("other", "Password", ":=", "a");
        insertRadGroupCheck("same", "Password", ":=", "a");
        insertRadReply("same", "Message", ":=", "a");

        service.deleteAuthentication("same", "user");
        assertThat(attributeRows("radcheck")).containsExactly("other Password := a");
        assertThat(attributeRows("radgroupcheck")).hasSize(1);

        service.deleteAuthentication("same", "group");
        assertThat(attributeRows("radgroupcheck")).isEmpty();
        assertThat(attributeRows("radreply")).hasSize(1);
    }

    @Test
    void deletingAuthorizationRemovesTheAttributesOfThatUserOrGroup() {
        insertRadReply("same", "Message", ":=", "a");
        insertRadReply("same", "Timeout", ":=", "a");
        insertRadReply("other", "Message", ":=", "a");
        insertRadGroupReply("same", "Message", ":=", "a");
        insertRadCheck("same", "Password", ":=", "a");

        service.deleteAuthorization("same", "user");
        assertThat(attributeRows("radreply")).containsExactly("other Message := a");
        assertThat(attributeRows("radgroupreply")).hasSize(1);

        service.deleteAuthorization("same", "group");
        assertThat(attributeRows("radgroupreply")).isEmpty();
        assertThat(attributeRows("radcheck")).hasSize(1);
    }

    @Test
    void deletingWithUnknownTypeIsRefused() {
        assertThatThrownBy(() -> service.deleteAuthentication("john", "nas"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.deleteAuthorization("john", null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void authenticationsHaveOneRowPerUserOrGroupAndOneColumnPerAttribute() {
        registerCheckAttribute("password", true);
        registerCheckAttribute("Expiration", false);
        insertRadCheck("john", "password", ":=", "secret");
        insertRadCheck("john", "Expiration", "==", "tomorrow");
        insertRadCheck("jane", "Expiration", "==", "never");
        insertRadGroupCheck("john", "password", ":=", "abc");

        AuthsDto result = service.getAuthentications(new Filter());

        assertThat(result.getColumnsSpec()).containsOnly(entry("name", "Name"), entry("type", "Type"),
                entry("password", "Password"), entry("Expiration", "Expiration"));
        assertThat(result.getColumnsSpec().keySet()).startsWith("name", "type");
        assertThat(result.getData()).containsExactlyInAnyOrder(
                row("john", "user", "password", ":= ******", "Expiration", "== tomorrow"),
                row("jane", "user", "Expiration", "== never"),
                row("john", "group", "password", ":= ***"));
    }

    @Test
    void authorizationsHaveOneRowPerUserOrGroupAndOneColumnPerAttribute() {
        registerReplyAttribute("message", true);
        registerReplyAttribute("Timeout", false);
        insertRadReply("john", "message", ":=", "secret");
        insertRadReply("john", "Timeout", "=", "60");
        insertRadReply("jane", "Timeout", "=", "30");
        insertRadGroupReply("john", "message", "+=", "abc");

        AuthsDto result = service.getAuthorizations(new Filter());

        assertThat(result.getColumnsSpec()).containsOnly(entry("name", "Name"), entry("type", "Type"),
                entry("message", "Message"), entry("Timeout", "Timeout"));
        assertThat(result.getColumnsSpec().keySet()).startsWith("name", "type");
        assertThat(result.getData()).containsExactlyInAnyOrder(
                row("john", "user", "message", ":= ******", "Timeout", "= 60"),
                row("jane", "user", "Timeout", "= 30"),
                row("john", "group", "message", "+= ***"));
    }

    @Test
    void authenticationSearchMatchesNamesAndVisibleValuesButNotSensitiveOnes() {
        registerCheckAttribute("Password", true);
        registerCheckAttribute("Expiration", false);
        insertRadCheck("john", "Password", ":=", "topsecret");
        insertRadCheck("jane", "Expiration", ":=", "tomorrow");
        insertRadGroupCheck("johnsons", "Expiration", ":=", "never");

        assertThat(names(service.getAuthentications(new Filter("john")))).containsExactlyInAnyOrder("john", "johnsons");
        assertThat(names(service.getAuthentications(new Filter("morrow")))).containsExactly("jane");
        assertThat(names(service.getAuthentications(new Filter("topsecret")))).isEmpty();
        assertThat(names(service.getAuthentications(new Filter("*")))).isEmpty();
        assertThat(names(service.getAuthentications(new Filter("")))).hasSize(3);
    }

    @Test
    void authorizationSearchMatchesNamesAndVisibleValuesButNotSensitiveOnes() {
        registerReplyAttribute("Message", true);
        registerReplyAttribute("Timeout", false);
        insertRadReply("john", "Message", ":=", "topsecret");
        insertRadReply("jane", "Timeout", ":=", "3600");
        insertRadGroupReply("johnsons", "Timeout", ":=", "10");

        assertThat(names(service.getAuthorizations(new Filter("john")))).containsExactlyInAnyOrder("john", "johnsons");
        assertThat(names(service.getAuthorizations(new Filter("360")))).containsExactly("jane");
        assertThat(names(service.getAuthorizations(new Filter("topsecret")))).isEmpty();
        assertThat(names(service.getAuthorizations(new Filter("*")))).isEmpty();
        assertThat(names(service.getAuthorizations(new Filter("")))).hasSize(3);
    }

    private void registerCheckAttribute(String name, boolean sensitive) {
        radman.update("INSERT INTO radcheck_attribute (name, sensitive_data) VALUES (?, ?)", name, sensitive);
    }

    private void registerReplyAttribute(String name, boolean sensitive) {
        radman.update("INSERT INTO radreply_attribute (name, sensitive_data) VALUES (?, ?)", name, sensitive);
    }

    private static List<String> names(AuthsDto auths) {
        return auths.getData().stream().map(row -> row.get("name")).collect(Collectors.toList());
    }

    private static Map<String, String> row(String name, String type, String... attributesAndValues) {
        Map<String, String> row = new HashMap<>();
        row.put("name", name);
        row.put("type", type);
        for (int i = 0; i < attributesAndValues.length; i += 2) {
            row.put(attributesAndValues[i], attributesAndValues[i + 1]);
        }
        return row;
    }

    private static AuthenticationDto authentication(AuthTarget target, String name, String attribute, RadiusOp op,
                                                    String value) {
        return fill(new AuthenticationDto(), target, name, attribute, op, value);
    }

    private static AuthorizationDto authorization(AuthTarget target, String name, String attribute, RadiusOp op,
                                                  String value) {
        return fill(new AuthorizationDto(), target, name, attribute, op, value);
    }

    private static <T extends AuthDto> T fill(T auth, AuthTarget target, String name, String attribute, RadiusOp op,
                                              String value) {
        auth.setAuthTarget(target);
        auth.setName(name);
        auth.setAttribute(attribute);
        auth.setOp(op);
        auth.setValue(value);
        return auth;
    }

}
