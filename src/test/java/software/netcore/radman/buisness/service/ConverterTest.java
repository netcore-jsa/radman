package software.netcore.radman.buisness.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.convert.support.DefaultConversionService;
import software.netcore.radman.buisness.service.accounting.dto.AccountingDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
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
import software.netcore.radman.data.internal.entity.AuthProvider;
import software.netcore.radman.data.internal.entity.RadCheckAttribute;
import software.netcore.radman.data.internal.entity.RadReplyAttribute;
import software.netcore.radman.data.internal.entity.RadiusGroup;
import software.netcore.radman.data.internal.entity.RadiusUser;
import software.netcore.radman.data.internal.entity.Role;
import software.netcore.radman.data.internal.entity.SystemUser;
import software.netcore.radman.data.radius.entity.Nas;
import software.netcore.radman.data.radius.entity.RadAcct;
import software.netcore.radman.data.radius.entity.RadCheck;
import software.netcore.radman.data.radius.entity.RadGroupCheck;
import software.netcore.radman.data.radius.entity.RadGroupReply;
import software.netcore.radman.data.radius.entity.RadHuntGroup;
import software.netcore.radman.data.radius.entity.RadReply;
import software.netcore.radman.data.radius.entity.RadUserGroup;
import software.netcore.radman.support.Beans;
import software.netcore.radman.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Converters are reached through the application's own conversion service, which also proves that they are registered.
 */
class ConverterTest extends IntegrationTest {

    @Autowired
    private DefaultConversionService conversionService;

    @Test
    void nothingIsLostBetweenEntitiesAndDtos() {
        assertRoundTrip(Nas.class, NasDto.class);
        assertRoundTrip(RadHuntGroup.class, NasGroupDto.class);
        assertRoundTrip(RadiusUser.class, RadiusUserDto.class);
        assertRoundTrip(RadiusGroup.class, RadiusGroupDto.class);
        assertRoundTrip(RadCheckAttribute.class, AuthenticationAttributeDto.class);
        assertRoundTrip(RadReplyAttribute.class, AuthorizationAttributeDto.class);
    }

    @Test
    void accountingRecordKeepsItsFields() {
        RadAcct entity = Beans.filled(RadAcct.class);

        // "realm" is left out: known issue B6
        assertThat(conversionService.convert(entity, AccountingDto.class))
                .isEqualToIgnoringGivenFields(entity, "realm");
    }

    @Test
    void membershipKeepsIdUserAndGroup() {
        RadUserGroup entity = Beans.filled(RadUserGroup.class);

        RadiusUserToGroupDto dto = conversionService.convert(entity, RadiusUserToGroupDto.class);
        assertThat(dto).isEqualToComparingOnlyGivenFields(entity, "id", "username", "groupName");
        assertThat(conversionService.convert(dto, RadUserGroup.class))
                .isEqualToComparingOnlyGivenFields(entity, "id", "username", "groupName");
    }

    @Test
    void assignmentsAreConvertedForUserAndGroupTables() {
        AuthenticationDto authentication = filledAuth(new AuthenticationDto());
        AuthorizationDto authorization = filledAuth(new AuthorizationDto());

        assertThat(conversionService.convert(authentication, RadCheck.class))
                .hasFieldOrPropertyWithValue("id", 7).hasFieldOrPropertyWithValue("username", "name")
                .hasFieldOrPropertyWithValue("attribute", "attribute").hasFieldOrPropertyWithValue("op", "+=")
                .hasFieldOrPropertyWithValue("value", "value");
        assertThat(conversionService.convert(authentication, RadGroupCheck.class))
                .hasFieldOrPropertyWithValue("id", 7).hasFieldOrPropertyWithValue("groupName", "name")
                .hasFieldOrPropertyWithValue("attribute", "attribute").hasFieldOrPropertyWithValue("op", "+=")
                .hasFieldOrPropertyWithValue("value", "value");
        assertThat(conversionService.convert(authorization, RadReply.class))
                .hasFieldOrPropertyWithValue("id", 7).hasFieldOrPropertyWithValue("username", "name")
                .hasFieldOrPropertyWithValue("attribute", "attribute").hasFieldOrPropertyWithValue("op", "+=")
                .hasFieldOrPropertyWithValue("value", "value");
        assertThat(conversionService.convert(authorization, RadGroupReply.class))
                .hasFieldOrPropertyWithValue("id", 7).hasFieldOrPropertyWithValue("groupName", "name")
                .hasFieldOrPropertyWithValue("attribute", "attribute").hasFieldOrPropertyWithValue("op", "+=")
                .hasFieldOrPropertyWithValue("value", "value");
    }

    @Test
    void localSystemUserKeepsPasswordHashAndPlainPasswordLength() {
        SystemUser entity = Beans.filled(SystemUser.class);
        entity.setPasswordLength(9);
        entity.setAuthProvider(AuthProvider.LOCAL);

        SystemUserDto dto = conversionService.convert(entity, SystemUserDto.class);
        assertThat(dto.getPassword()).isEqualTo(entity.getPassword());
        assertThat(dto.getPasswordLength()).isEqualTo(9);
        assertThat(conversionService.convert(dto, SystemUser.class)).isEqualToComparingFieldByField(entity);
    }

    @Test
    void ldapSystemUserNeverCarriesPassword() {
        SystemUser entity = Beans.filled(SystemUser.class);
        entity.setAuthProvider(AuthProvider.LDAP);

        SystemUserDto dto = conversionService.convert(entity, SystemUserDto.class);
        assertThat(dto.getPassword()).isNull();
        assertThat(dto.getPasswordLength()).isZero();

        dto.setPassword("typed");
        SystemUser converted = conversionService.convert(dto, SystemUser.class);
        assertThat(converted.getPassword()).isNull();
        assertThat(converted.getPasswordLength()).isZero();
        assertThat(converted).isEqualToIgnoringGivenFields(entity, "password", "passwordLength");
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void rolesHaveTheSameNamesOnBothSides(Role role) {
        assertThat(conversionService.convert(role, RoleDto.class).name()).isEqualTo(role.name());
        assertThat(conversionService.convert(RoleDto.valueOf(role.name()), Role.class)).isEqualTo(role);
    }

    @ParameterizedTest
    @EnumSource(AuthProvider.class)
    void authProvidersHaveTheSameNamesOnBothSides(AuthProvider provider) {
        assertThat(conversionService.convert(provider, AuthProviderDto.class).name()).isEqualTo(provider.name());
        assertThat(conversionService.convert(AuthProviderDto.valueOf(provider.name()), AuthProvider.class))
                .isEqualTo(provider);
    }

    private <E, D> void assertRoundTrip(Class<E> entityType, Class<D> dtoType) {
        E entity = Beans.filled(entityType);
        D dto = conversionService.convert(entity, dtoType);
        assertThat(dto).isEqualToComparingFieldByField(entity);
        assertThat(conversionService.convert(dto, entityType)).isEqualToComparingFieldByField(entity);
    }

    private static <T extends AuthDto> T filledAuth(T auth) {
        auth.setId(7);
        auth.setName("name");
        auth.setAttribute("attribute");
        auth.setOp(RadiusOp.OP4);
        auth.setValue("value");
        return auth;
    }

}
