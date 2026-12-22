package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.select.Select;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthenticationAttributeDto;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.ui.component.wizard.WizardStep;
import software.netcore.radman.ui.support.BeanCopy;
import software.netcore.radman.ui.view.attributes.widget.AttributeForm;

/**
 * @since v. 1.0.3
 */
class AttributeStep extends WizardStep<NewEntityDto> {

    private static final String AUTHENTICATION = "Authentication attribute";
    private static final String AUTHORIZATION = "Authorization attribute";

    private final EntityCreationService creationService;
    private final Select<String> type = new Select<>(AUTHENTICATION, AUTHORIZATION);

    /** For both types, as they have the same fields. The class given to it says nothing about the chosen type. */
    private final AttributeForm<AuthenticationAttributeDto> form =
            new AttributeForm<>(AuthenticationAttributeDto.class);

    AttributeStep(EntityCreationService creationService) {
        super("New attribute");
        this.creationService = creationService;
        type.setLabel("Type");
        type.setWidthFull();
        type.setRequiredIndicatorVisible(true);
        type.addValueChangeListener(event -> {
            type.setInvalid(false);
            // the name may be taken for the other type only
            form.getName().setInvalid(false);
        });
        add(type, form);
    }

    @Override
    protected boolean isValid() {
        boolean hasType = FieldChecks.isFilled(type, "Type is required");
        boolean hasValidFields = form.isValid();
        return hasType && hasValidFields
                && FieldChecks.isNew(form.getName(), () -> creationService.checkAttributeName(getAttribute()));
    }

    private AttributeDto getAttribute() {
        AttributeDto attribute = AUTHENTICATION.equals(type.getValue())
                ? new AuthenticationAttributeDto() : new AuthorizationAttributeDto();
        BeanCopy.<AttributeDto>copy(form.getBean(), attribute);
        return attribute;
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        data.setAttribute(getAttribute());
    }

}
