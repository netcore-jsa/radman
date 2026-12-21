package software.netcore.radman.ui.converter;

import com.vaadin.flow.data.binder.Result;
import com.vaadin.flow.data.binder.ValueContext;
import org.junit.jupiter.api.Test;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;

import static org.assertj.core.api.Assertions.assertThat;

class ConvertersTest {

    private final ValueContext context = new ValueContext();

    @Test
    void numberFieldValueIsConvertedToInteger() {
        DoubleToIntegerConverter converter = new DoubleToIntegerConverter();

        assertThat(value(converter.convertToModel(1812.0, context))).isEqualTo(1812);
        assertThat(value(converter.convertToModel(null, context))).isNull();
        assertThat(converter.convertToPresentation(1812, context)).isEqualTo(1812.0);
        assertThat(converter.convertToPresentation(null, context)).isNull();
    }

    @Test
    void selectedUserIsStoredByName() {
        RadiusUserDtoToNameConverter converter = new RadiusUserDtoToNameConverter();
        RadiusUserDto user = new RadiusUserDto();
        user.setUsername("john");

        assertThat(value(converter.convertToModel(user, context))).isEqualTo("john");
        assertThat(converter.convertToPresentation("john", context)).isSameAs(user);
    }

    @Test
    void selectedGroupIsStoredByName() {
        RadiusGroupDtoToNameConverter converter = new RadiusGroupDtoToNameConverter();
        RadiusGroupDto group = new RadiusGroupDto();
        group.setName("staff");

        assertThat(value(converter.convertToModel(group, context))).isEqualTo("staff");
        assertThat(converter.convertToPresentation("staff", context)).isSameAs(group);
    }

    @Test
    void selectedAttributeIsStoredByName() {
        AttributeDtoToNameConverter<AuthenticationAttributeDto> converter = new AttributeDtoToNameConverter<>();
        AuthenticationAttributeDto attribute = new AuthenticationAttributeDto();
        attribute.setName("Password");

        assertThat(value(converter.convertToModel(attribute, context))).isEqualTo("Password");
        assertThat(converter.convertToPresentation("Password", context)).isSameAs(attribute);
    }

    /**
     * The empty name makes the "is required" rule of the DTO fail, and an empty form shows no selection.
     */
    @Test
    void missingSelectionIsStoredAsEmptyName() {
        assertThat(value(new RadiusUserDtoToNameConverter().convertToModel(null, context))).isEmpty();
        assertThat(value(new RadiusGroupDtoToNameConverter().convertToModel(null, context))).isEmpty();
        assertThat(value(new AttributeDtoToNameConverter<>().convertToModel(null, context))).isEmpty();

        assertThat(new RadiusUserDtoToNameConverter().convertToPresentation(null, context)).isNull();
        assertThat(new RadiusGroupDtoToNameConverter().convertToPresentation(null, context)).isNull();
        assertThat(new AttributeDtoToNameConverter<>().convertToPresentation(null, context)).isNull();
    }

    private static <T> T value(Result<T> result) {
        return result.getOrThrow(IllegalStateException::new);
    }

}
