package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Span;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.ui.component.wizard.WizardStep;

/**
 * Assigns the new attribute to one user or group, unless all fields are left empty.
 *
 * @since v. 1.1.0
 */
class AttributeAssignmentStep<T> extends WizardStep<NewEntityDto> {

    private final AuthTarget target;
    private final ComboBox<T> name;
    private final AssignmentFields fields;
    private final EntityCreationService creationService;
    private AttributeDto attribute;

    AttributeAssignmentStep(String title, AuthTarget target, ComboBox<T> name,
                            EntityCreationService creationService) {
        super(title);
        this.target = target;
        this.name = name;
        this.creationService = creationService;
        fields = new AssignmentFields(name, "Name is required", true);
        add(new Span("Leave all fields empty to skip this step."), fields);
    }

    @Override
    protected void onEnter(NewEntityDto data) {
        attribute = data.getAttribute();
        fields.setSensitive(attribute.isSensitiveData());
        // the error may be about another attribute
        name.setInvalid(false);
    }

    @Override
    protected boolean isValid() {
        return fields.isEmpty() || fields.isComplete()
                && FieldChecks.isNew(name, () -> creationService.checkAssignment(getAssignment()));
    }

    private AuthDto getAssignment() {
        AuthDto dto = isAuthentication() ? new AuthenticationDto() : new AuthorizationDto();
        return fields.assign(attribute).writeTo(dto, target, name.getItemLabelGenerator().apply(name.getValue()));
    }

    private boolean isAuthentication() {
        return attribute instanceof AuthenticationAttributeDto;
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        if (fields.isEmpty()) {
            return;
        }
        if (isAuthentication()) {
            data.getAuthentications().add((AuthenticationDto) getAssignment());
        } else {
            data.getAuthorizations().add((AuthorizationDto) getAssignment());
        }
    }

}
