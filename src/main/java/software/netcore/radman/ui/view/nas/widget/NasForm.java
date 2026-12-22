package software.netcore.radman.ui.view.nas.widget;

import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import lombok.Getter;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.ui.converter.DoubleToIntegerConverter;

public class NasForm extends FormLayout {

    @Getter
    final Binder<NasDto> binder;
    @Getter
    private final TextField name;

    public NasForm() {
        name = new TextField("Name");
        name.setValueChangeMode(ValueChangeMode.EAGER);
        TextField shortName = new TextField("Short name");
        shortName.setValueChangeMode(ValueChangeMode.EAGER);
        TextField type = new TextField("Type");
        type.setValueChangeMode(ValueChangeMode.EAGER);
        PortField port = new PortField();
        port.setValueChangeMode(ValueChangeMode.EAGER);
        PasswordField secret = new PasswordField("Secret");
        secret.setValueChangeMode(ValueChangeMode.EAGER);
        TextField server = new TextField("Server");
        server.setValueChangeMode(ValueChangeMode.EAGER);
        TextField community = new TextField("Community");
        community.setValueChangeMode(ValueChangeMode.EAGER);
        TextArea description = new TextArea("Description");
        description.setValueChangeMode(ValueChangeMode.EAGER);

        setWidthFull();
        setMaxWidth("700px");
        add(name, shortName, server, port, secret, type, community, description);
        setResponsiveSteps(
                new FormLayout.ResponsiveStep("0px", 1),
                new FormLayout.ResponsiveStep("450px", 2));

        binder = new BeanValidationBinder<>(NasDto.class);
        binder.bind(name, "nasName");
        binder.bind(shortName, "shortName");
        binder.bind(type, "type");
        binder.forField(port)
                .withConverter(new DoubleToIntegerConverter("Port must be number " +
                        "between 1 and " + 65535 + "."))
                .bind("ports");
        binder.bind(secret, "secret");
        binder.bind(server, "server");
        binder.bind(community, "community");
        binder.bind(description, "description");
    }

    public boolean isValid() {
        return binder.validate().isOk();
    }

    public NasDto getBean() {
        return binder.getBean();
    }

    public void setBean(NasDto nasDto) {
        // Removing the old bean clears the fields. Without that a typed "48.0" would stay, as it equals the stored 48.
        binder.removeBean();
        binder.setBean(nasDto);
    }

    /**
     * Number field that shows its value without decimals, "48" instead of "48.0". What the user types is not changed.
     *
     * @since v. 1.1.0
     */
    private static class PortField extends NumberField {

        PortField() {
            super("Port");
        }

        @Override
        protected void setPresentationValue(Double value) {
            super.setPresentationValue(value);
            if (value != null) {
                getElement().setProperty("value", String.valueOf(value.intValue()));
            }
        }

    }

}
