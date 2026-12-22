package software.netcore.radman.buisness.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.auth.dto.RadiusOp;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;
import software.netcore.radman.buisness.service.user.system.dto.AuthProviderDto;
import software.netcore.radman.buisness.service.user.system.dto.RoleDto;
import software.netcore.radman.buisness.service.user.system.dto.SystemUserDto;

import javax.validation.Validation;
import javax.validation.Validator;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rules that the dialogs enforce through BeanValidationBinder, with the messages a user sees.
 */
class DtoValidationTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void nas() {
        NasDto nas = new NasDto();
        assertThat(violations(nas)).containsExactly("nasName: Name is required", "secret: Secret is required");

        nas.setNasName("ab");
        nas.setSecret(text(61));
        assertThat(violations(nas)).containsExactly(
                "nasName: Name length has to be within 3 to 128 characters",
                "secret: Secret length can be maximally 60 characters");

        nas.setNasName("abc");
        nas.setSecret("s");
        assertThat(violations(nas)).isEmpty();
        nas.setNasName(text(128));
        nas.setSecret(text(60));
        assertThat(violations(nas)).isEmpty();
        nas.setNasName(text(129));
        assertThat(violations(nas)).hasSize(1);
    }

    @Test
    void optionalNasFieldsAreLimitedByTheirColumns() {
        NasDto nas = new NasDto();
        nas.setNasName("name");
        nas.setSecret("secret");
        nas.setShortName(text(32));
        nas.setType(text(30));
        nas.setServer(text(64));
        nas.setCommunity(text(50));
        nas.setDescription(text(200));
        assertThat(violations(nas)).isEmpty();

        nas.setShortName(text(33));
        nas.setType(text(31));
        nas.setServer(text(65));
        nas.setCommunity(text(51));
        nas.setDescription(text(201));
        assertThat(violations(nas)).containsExactly(
                "community: Community length can be maximally 50 characters",
                "description: Description length can be maximally 200 characters",
                "server: Server length can be maximally 64 characters",
                "shortName: Short name length can be maximally 32 characters",
                "type: Type length can be maximally 30 characters");
    }

    @Test
    void nasPortIsPortNumber() {
        NasDto nas = new NasDto();
        nas.setNasName("name");
        nas.setSecret("secret");
        for (int valid : new int[]{1, 65535}) {
            nas.setPorts(valid);
            assertThat(violations(nas)).isEmpty();
        }
        for (int invalid : new int[]{-1, 0, 65536}) {
            nas.setPorts(invalid);
            assertThat(violations(nas)).containsExactly("ports: Port number has to be within range 1 to 65535");
        }
    }

    @Test
    void nasGroup() {
        NasGroupDto group = new NasGroupDto();
        assertThat(violations(group)).containsExactly(
                "groupName: Group name is required", "nasIpAddress: IP address is required");

        group.setGroupName(text(65));
        group.setNasIpAddress(text(16));
        assertThat(violations(group)).containsExactly(
                "groupName: Group name length can be maximally 64 characters",
                "nasIpAddress: IP address length can be maximally 15 characters");

        group.setGroupName(text(64));
        group.setNasIpAddress("255.255.255.255");
        group.setNasPortId(text(15));
        assertThat(violations(group)).isEmpty();
        group.setNasPortId(text(16));
        assertThat(violations(group)).containsExactly("nasPortId: Port ID length can be maximally 15 characters");
    }

    @Test
    void radiusUser() {
        RadiusUserDto user = new RadiusUserDto();
        assertThat(violations(user)).containsExactly("username: Username is required");
        for (int invalid : new int[]{1, 65}) {
            user.setUsername(text(invalid));
            assertThat(violations(user)).containsExactly(
                    "username: Username length cannot be less than 2 and more than 64 characters");
        }
        for (int valid : new int[]{2, 64}) {
            user.setUsername(text(valid));
            assertThat(violations(user)).isEmpty();
        }
    }

    @Test
    void radiusGroup() {
        RadiusGroupDto group = new RadiusGroupDto();
        assertThat(violations(group)).containsExactly("name: Name is required");
        for (int invalid : new int[]{1, 65}) {
            group.setName(text(invalid));
            assertThat(violations(group)).containsExactly(
                    "name: Name length cannot be less than 2 and more than 64 characters");
        }
        for (int valid : new int[]{2, 64}) {
            group.setName(text(valid));
            assertThat(violations(group)).isEmpty();
        }
    }

    @Test
    void attributes() {
        for (AttributeDto attribute : new AttributeDto[]{
                new AuthenticationAttributeDto(), new AuthorizationAttributeDto()}) {
            assertThat(violations(attribute)).containsExactly("name: Name is required");
            for (int invalid : new int[]{1, 65}) {
                attribute.setName(text(invalid));
                assertThat(violations(attribute)).containsExactly(
                        "name: Attribute name length cannot be less than 2 and more than 64 characters");
            }
            for (int valid : new int[]{2, 64}) {
                attribute.setName(text(valid));
                assertThat(violations(attribute)).isEmpty();
            }
            attribute.setDescription(text(255));
            assertThat(violations(attribute)).isEmpty();
            attribute.setDescription(text(256));
            assertThat(violations(attribute)).containsExactly(
                    "description: Description length can be maximally 255 characters");
        }
    }

    @Test
    void membership() {
        RadiusUserToGroupDto membership = new RadiusUserToGroupDto();
        assertThat(violations(membership)).containsExactly(
                "groupName: Group name is required", "username: Username is required");

        membership.setUsername("u");
        membership.setGroupName("g");
        assertThat(violations(membership)).isEmpty();
    }

    @Test
    void assignments() {
        for (AuthDto auth : new AuthDto[]{new AuthenticationDto(), new AuthorizationDto()}) {
            assertThat(violations(auth)).containsExactly("attribute: Attribute is required",
                    "authTarget: Type is required", "name: Name is required", "op: Operation is required",
                    "value: Value is required");

            auth.setAttribute("a");
            auth.setAuthTarget(AuthTarget.RADIUS_USER);
            auth.setName("n");
            auth.setOp(RadiusOp.OP1);
            auth.setValue("v");
            assertThat(violations(auth)).isEmpty();
        }
    }

    @Test
    void systemUserRequiresEveryField() {
        SystemUserDto user = new SystemUserDto();
        assertThat(violations(user)).containsExactly(
                "password: Password is required", "username: Username is required");

        user.setUsername("admin");
        user.setPassword("Passw0rd");
        assertThat(violations(user)).containsExactly(
                "authProvider: Authentication provider is required", "role: Role is required");

        user.setRole(RoleDto.ADMIN);
        user.setAuthProvider(AuthProviderDto.LOCAL);
        assertThat(violations(user)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "john.doe", "john_doe-1", "john@example.com"})
    void validSystemUserNames(String username) {
        assertThat(violations(systemUser(username, "Passw0rd"))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "john doe", "john+doe", "j\u00f3hn", "john/doe"})
    void invalidSystemUserNames(String username) {
        assertThat(violations(systemUser(username, "Passw0rd"))).hasSize(1)
                .first().asString().startsWith("username: Username can consist of letters, numbers");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Passw0rd", "aB3!@#$%^&*()-_=+.:;?"})
    void validPasswords(String password) {
        assertThat(violations(systemUser("admin", password))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Passw0r", "password1", "PASSWORD1", "Password", "Pass w0rd", "P\u00e1ssw0rd"})
    void invalidPasswords(String password) {
        assertThat(violations(systemUser("admin", password))).hasSize(1)
                .first().asString().startsWith("password: Password requires one lowercase letter");
    }

    @Test
    void lengthLimitsOfSystemUser() {
        assertThat(violations(systemUser(text(64), "aB3" + text(61)))).isEmpty();
        assertThat(violations(systemUser(text(65), "aB3" + text(62)))).hasSize(2);
    }

    private static SystemUserDto systemUser(String username, String password) {
        SystemUserDto user = new SystemUserDto();
        user.setUsername(username);
        user.setPassword(password);
        user.setRole(RoleDto.ADMIN);
        user.setAuthProvider(AuthProviderDto.LOCAL);
        return user;
    }

    private static List<String> violations(Object dto) {
        return VALIDATOR.validate(dto).stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted()
                .collect(Collectors.toList());
    }

    private static String text(int length) {
        return String.join("", Collections.nCopies(length, "x"));
    }

}
