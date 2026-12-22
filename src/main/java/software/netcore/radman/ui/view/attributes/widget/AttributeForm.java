package software.netcore.radman.ui.view.attributes.widget;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import lombok.Getter;
import org.springframework.beans.BeanUtils;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;

public class AttributeForm<T extends AttributeDto> extends FormLayout {

    private final Binder<T> binder;
    @Getter
    private final TextField name;

    public AttributeForm(Class<T> clazz) {
        name = new TextField("Name");
        name.setValueChangeMode(ValueChangeMode.EAGER);
        name.setWidthFull();
        TextArea description = new TextArea("Description");
        description.setValueChangeMode(ValueChangeMode.EAGER);
        description.setWidthFull();
        Checkbox sensitive = new Checkbox("Sensitive");
        sensitive.setWidthFull();
        SensitiveDataWarning sensitiveDataWarning = new SensitiveDataWarning("Creating an attribute as");

        binder = new BeanValidationBinder<>(clazz);
        binder.setBean(BeanUtils.instantiateClass(clazz));
        binder.bind(name, "name");
        binder.bind(description, "description");
        binder.bind(sensitive, "sensitiveData");

        sensitive.addValueChangeListener(event -> {
            if (event.getValue()) {
                add(sensitiveDataWarning);
            } else {
                remove(sensitiveDataWarning);
            }
        });

        add(name);
        add(description);
        add(sensitive);
    }

    public boolean isValid() {
        return binder.validate().isOk();
    }

    public T getBean() {
        return binder.getBean();
    }

    public void setBean(T attributeDto) {
        binder.setBean(attributeDto);
    }

}
