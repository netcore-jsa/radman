package software.netcore.radman.ui.view.user_groups.widget;

import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import lombok.Getter;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;

public class UserGroupsForm extends FormLayout {

    private final Binder<RadiusGroupDto> binder;
    @Getter
    private final TextField name;

    public UserGroupsForm() {
        name = new TextField("Name");
        name.setValueChangeMode(ValueChangeMode.EAGER);
        TextField description = new TextField("Description");
        description.setValueChangeMode(ValueChangeMode.EAGER);

        binder = new BeanValidationBinder<>(RadiusGroupDto.class);
        binder.bind(name, "name");
        binder.bind(description, "description");

        add(name, description);
    }

    public boolean isValid() {
        return binder.validate().isOk();
    }

    public RadiusGroupDto getBean() {
        return binder.getBean();
    }

    public void setBean(RadiusGroupDto radiusGroupDto) {
        binder.setBean(radiusGroupDto);
    }

}
