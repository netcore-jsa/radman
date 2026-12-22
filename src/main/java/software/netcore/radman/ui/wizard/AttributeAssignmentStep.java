package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Span;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.ui.component.wizard.WizardStep;

/**
 * Assigns the new attribute to one user or group, unless all fields are left empty.
 *
 * @since v. 1.0.3
 */
class AttributeAssignmentStep<T> extends WizardStep<NewEntityDto> {

    private final AuthTarget target;
    private final ComboBox<T> name;
    private final AssignmentFields fields;

    AttributeAssignmentStep(String title, AuthTarget target, ComboBox<T> name) {
        super(title);
        this.target = target;
        this.name = name;
        fields = new AssignmentFields(name, "Name is required", true);
        add(new Span("Leave all fields empty to skip this step."), fields);
    }

    @Override
    protected void onEnter(NewEntityDto data) {
        fields.setSensitive(data.getAttribute().isSensitiveData());
    }

    @Override
    protected boolean isValid() {
        return fields.isEmpty() || fields.isComplete();
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        if (fields.isEmpty()) {
            return;
        }
        String chosenName = name.getItemLabelGenerator().apply(name.getValue());
        Assignment assignment = fields.assign(data.getAttribute());
        if (data.getAttribute() instanceof AuthenticationAttributeDto) {
            data.getAuthentications().add(assignment.writeTo(new AuthenticationDto(), target, chosenName));
        } else {
            data.getAuthorizations().add(assignment.writeTo(new AuthorizationDto(), target, chosenName));
        }
    }

}
