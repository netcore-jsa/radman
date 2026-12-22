package software.netcore.radman.ui.component;

import com.vaadin.flow.component.ItemLabelGenerator;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AttributeFilter;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupFilter;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserFilter;
import software.netcore.radman.ui.support.OffsetPageRequest;

import java.util.function.BiFunction;
import java.util.function.ToLongFunction;

/**
 * Combo boxes that offer everything RadMan knows of one kind. They load the entries in parts, and filter by name.
 *
 * @since v. 1.1.0
 */
public final class EntityComboBoxes {

    private EntityComboBoxes() {
    }

    public static ComboBox<RadiusUserDto> users(RadiusUserService service) {
        return comboBox("Username", RadiusUserDto::getUsername,
                (name, page) -> service.pageRadiusUsers(new RadiusUserFilter(name, true, false), page),
                name -> service.countRadiusUsers(new RadiusUserFilter(name, true, false)));
    }

    public static ComboBox<RadiusGroupDto> groups(RadiusUserService service) {
        return comboBox("Group name", RadiusGroupDto::getName,
                (name, page) -> service.pageRadiusUsersGroup(new RadiusGroupFilter(name, true, false), page),
                name -> service.countRadiusUsersGroup(new RadiusGroupFilter(name, true, false)));
    }

    public static ComboBox<AuthenticationAttributeDto> authenticationAttributes(AttributeService service) {
        return comboBox("Attribute", AttributeDto::getName,
                (name, page) -> service.pageAuthenticationAttributeRecords(
                        new AttributeFilter(name, true, false), page),
                name -> service.countAuthenticationAttributeRecords(new AttributeFilter(name, true, false)));
    }

    public static ComboBox<AuthorizationAttributeDto> authorizationAttributes(AttributeService service) {
        return comboBox("Attribute", AttributeDto::getName,
                (name, page) -> service.pageAuthorizationAttributeRecords(
                        new AttributeFilter(name, true, false), page),
                name -> service.countAuthorizationAttributeRecords(new AttributeFilter(name, true, false)));
    }

    private static <T> ComboBox<T> comboBox(String label, ItemLabelGenerator<T> nameOf,
                                            BiFunction<String, Pageable, Page<T>> pageByName,
                                            ToLongFunction<String> countByName) {
        ComboBox<T> comboBox = new ComboBox<>(label);
        comboBox.setItemLabelGenerator(nameOf);
        comboBox.setDataProvider(new CallbackDataProvider<>(
                query -> pageByName.apply(query.getFilter().orElse(null), new OffsetPageRequest(
                        query.getOffset(), query.getLimit(), new Sort(Sort.Direction.ASC, "id"))).stream(),
                query -> (int) countByName.applyAsLong(query.getFilter().orElse(null))));
        return comboBox;
    }

}
