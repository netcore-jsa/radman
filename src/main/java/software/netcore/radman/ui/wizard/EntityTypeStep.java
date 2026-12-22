package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.radiobutton.RadioGroupVariant;
import com.vaadin.flow.data.renderer.TextRenderer;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.ui.component.wizard.WizardStep;

import java.util.function.Consumer;

/**
 * @since v. 1.1.0
 */
class EntityTypeStep extends WizardStep<NewEntityDto> {

    private final RadioButtonGroup<EntityType> type = new RadioButtonGroup<>();

    /**
     * @param onChange called each time another type is picked
     */
    EntityTypeStep(Consumer<EntityType> onChange) {
        super("Add");
        type.setLabel("Type");
        type.setItems(EntityType.values());
        type.setRenderer(new TextRenderer<>(EntityType::getCaption));
        type.addThemeVariants(RadioGroupVariant.LUMO_VERTICAL);
        type.setErrorMessage("Type is required");
        type.addValueChangeListener(event -> {
            type.setInvalid(false);
            onChange.accept(event.getValue());
        });
        add(type);
    }

    @Override
    protected boolean isValid() {
        type.setInvalid(type.isEmpty());
        return !type.isInvalid();
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        // the type only decides about the steps
    }

}
