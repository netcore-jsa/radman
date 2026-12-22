package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.radiobutton.RadioGroupVariant;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.ui.component.wizard.WizardStep;

/**
 * @since v. 1.0.3
 */
class NasToGroupStep extends WizardStep<NewEntityDto> {

    private static final String NO = "No";
    private static final String EXISTING_GROUP = "Existing group";
    private static final String NEW_GROUP = "New group";

    private final RadioButtonGroup<String> choice = new RadioButtonGroup<>();
    private final Binder<NasGroupDto> existingGroupBinder = new BeanValidationBinder<>(NasGroupDto.class);
    private final Binder<NasGroupDto> newGroupBinder = new BeanValidationBinder<>(NasGroupDto.class);

    NasToGroupStep(NasService nasService) {
        super("Add NAS to group?");

        ComboBox<String> existingGroup = new ComboBox<>("Group name");
        existingGroup.setItems(nasService.getNasGroupNames());
        existingGroupBinder.bind(existingGroup, "groupName");
        TextField newGroup = new TextField("Group name");
        newGroup.setValueChangeMode(ValueChangeMode.EAGER);
        newGroupBinder.bind(newGroup, "groupName");

        choice.setItems(NO, EXISTING_GROUP, NEW_GROUP);
        choice.addThemeVariants(RadioGroupVariant.LUMO_VERTICAL);
        choice.addValueChangeListener(event -> {
            existingGroup.setVisible(EXISTING_GROUP.equals(event.getValue()));
            newGroup.setVisible(NEW_GROUP.equals(event.getValue()));
        });
        existingGroup.setRequiredIndicatorVisible(true);
        newGroup.setRequiredIndicatorVisible(true);
        existingGroup.setVisible(false);
        newGroup.setVisible(false);
        choice.setValue(NO);
        add(choice, existingGroup, newGroup);
    }

    private Binder<NasGroupDto> binder() {
        return EXISTING_GROUP.equals(choice.getValue()) ? existingGroupBinder : newGroupBinder;
    }

    @Override
    protected boolean isValid() {
        return NO.equals(choice.getValue()) || binder().validate().isOk();
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        if (!NO.equals(choice.getValue())) {
            NasGroupDto nasGroup = new NasGroupDto();
            binder().writeBeanIfValid(nasGroup);
            nasGroup.setNasIpAddress(data.getNas().getNasName());
            data.getNasGroups().add(nasGroup);
        }
    }

}
