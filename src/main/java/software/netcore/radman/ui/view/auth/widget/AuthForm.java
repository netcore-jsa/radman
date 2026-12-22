package software.netcore.radman.ui.view.auth.widget;

import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.AbstractSinglePropertyField;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import lombok.NonNull;
import org.springframework.beans.BeanUtils;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.RadiusOp;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.ui.component.EntityComboBoxes;
import software.netcore.radman.ui.converter.AttributeDtoToNameConverter;
import software.netcore.radman.ui.converter.RadiusGroupDtoToNameConverter;
import software.netcore.radman.ui.converter.RadiusUserDtoToNameConverter;

/**
 * Fields for one assigned attribute. The binder must not have a bean of its own, which it would write to on each input:
 * the fields for name and value are replaced while the form is open, and such a binder writes the old value into the new
 * field, and fails after a field with an invalid value was removed.
 */
public class AuthForm<T extends AuthDto, U extends AttributeDto> extends Div {

    private final Class<T> clazz;
    private final Binder<T> binder;

    private AbstractSinglePropertyField<? extends AbstractField<?, ?>, String> value;

    public AuthForm(@NonNull Class<T> clazz,
                    @NonNull RadiusUserService userService,
                    @NonNull ComboBox<U> attribute) {
        this.clazz = clazz;
        binder = new BeanValidationBinder<>(clazz);

        HorizontalLayout authTargetConfigLayout = new HorizontalLayout();
        ComboBox<RadiusUserDto> username = EntityComboBoxes.users(userService);
        ComboBox<RadiusGroupDto> groupName = EntityComboBoxes.groups(userService);

        Select<AuthTarget> authTargetSelect = new Select<>(AuthTarget.values());
        authTargetSelect.setLabel("Type");
        authTargetSelect.setItemLabelGenerator(AuthTarget::getValue);
        authTargetSelect.setTextRenderer(AuthTarget::getValue);
        authTargetSelect.addValueChangeListener(event -> {
            binder.removeBinding("name");
            authTargetConfigLayout.removeAll();
            if (event.getValue() == AuthTarget.RADIUS_USER) {
                authTargetConfigLayout.add(username);
                binder.forField(username)
                        .withConverter(new RadiusUserDtoToNameConverter())
                        .bind("name");
            } else {
                authTargetConfigLayout.add(groupName);
                binder.forField(groupName)
                        .withConverter(new RadiusGroupDtoToNameConverter())
                        .bind("name");
            }
            authTargetConfigLayout.add(authTargetSelect);
        });
        authTargetSelect.setEmptySelectionAllowed(false);
        authTargetConfigLayout.add(authTargetSelect);

        HorizontalLayout attrConfigLayout = new HorizontalLayout();
        attribute.addValueChangeListener(event -> {
            if (event.getValue() != null && event.getValue().isSensitiveData()) {
                if (!(value instanceof PasswordField)) {
                    AbstractSinglePropertyField<? extends AbstractField<?, ?>, String> newValueField
                            = buildPasswordValueField();
                    attrConfigLayout.replace(value, newValueField);
                    value = newValueField;
                }
            } else {
                if (!(value instanceof TextField)) {
                    AbstractSinglePropertyField<? extends AbstractField<?, ?>, String> newValueField
                            = buildTextValueField();
                    attrConfigLayout.replace(value, newValueField);
                    value = newValueField;
                }
            }
        });

        Select<RadiusOp> opSelect = new Select<>(RadiusOp.values());
        opSelect.setLabel("Operation");
        opSelect.setItemLabelGenerator(RadiusOp::getValue);
        opSelect.setTextRenderer(RadiusOp::getValue);
        opSelect.setWidth("75px");
        value = buildTextValueField();

        binder.bind(authTargetSelect, "authTarget");
        binder.forField(attribute)
                .withConverter(new AttributeDtoToNameConverter<>())
                .bind("attribute");
        binder.bind(opSelect, "op");

        authTargetSelect.setValue(AuthTarget.RADIUS_USER);
        attrConfigLayout.add(attribute, opSelect, value);
        add(authTargetConfigLayout, attrConfigLayout);
    }

    private AbstractSinglePropertyField<? extends AbstractField<?, ?>, String> buildTextValueField() {
        binder.removeBinding("value");
        TextField valueField = new TextField("Value");
        valueField.setValueChangeMode(ValueChangeMode.EAGER);
        valueField.setClearButtonVisible(false);
        binder.bind(valueField, "value");
        return valueField;
    }

    private AbstractSinglePropertyField<? extends AbstractField<?, ?>, String> buildPasswordValueField() {
        binder.removeBinding("value");
        PasswordField valueField = new PasswordField("Value");
        valueField.setValueChangeMode(ValueChangeMode.EAGER);
        valueField.setClearButtonVisible(false);
        binder.bind(valueField, "value");
        return valueField;
    }

    public boolean isValid() {
        return binder.validate().isOk();
    }

    /**
     * New bean with the input. Complete only if the form is valid.
     */
    public T getBean() {
        T authDto = BeanUtils.instantiateClass(clazz);
        binder.writeBeanIfValid(authDto);
        return authDto;
    }

    /**
     * Fills the fields. The given bean stays as it is.
     */
    public void setBean(T authDto) {
        binder.readBean(authDto);
    }

}
