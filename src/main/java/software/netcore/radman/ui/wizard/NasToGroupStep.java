package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.radiobutton.RadioGroupVariant;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.BeanValidationBinder;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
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

    private final NasService nasService;
    private final EntityCreationService creationService;
    private final RadioButtonGroup<String> choice = new RadioButtonGroup<>();
    private final ComboBox<String> existingGroup = new ComboBox<>("Group name");
    private final TextField newGroup = new TextField("Group name");
    private final Binder<NasGroupDto> existingGroupBinder = new BeanValidationBinder<>(NasGroupDto.class);
    private final Binder<NasGroupDto> newGroupBinder = new BeanValidationBinder<>(NasGroupDto.class);
    private boolean groupsLoaded;
    private String nasName;

    NasToGroupStep(NasService nasService, EntityCreationService creationService) {
        super("Add NAS to group?");
        this.nasService = nasService;
        this.creationService = creationService;

        existingGroupBinder.bind(existingGroup, "groupName");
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

    @Override
    protected void onEnter(NewEntityDto data) {
        if (!groupsLoaded) {
            // not in the constructor: the wizard shows an error only if it happens here
            existingGroup.setItems(nasService.getNasGroupNames());
            groupsLoaded = true;
        }
        nasName = data.getNas().getNasName();
        // the error may be about another NAS name
        existingGroup.setInvalid(false);
        newGroup.setInvalid(false);
    }

    private NasGroupDto getNasGroup() {
        NasGroupDto nasGroup = new NasGroupDto();
        nasGroup.setGroupName(isExistingGroup() ? existingGroup.getValue() : newGroup.getValue());
        nasGroup.setNasIpAddress(nasName);
        return nasGroup;
    }

    private boolean isExistingGroup() {
        return EXISTING_GROUP.equals(choice.getValue());
    }

    @Override
    protected boolean isValid() {
        if (NO.equals(choice.getValue())) {
            return true;
        }
        Binder<NasGroupDto> binder = isExistingGroup() ? existingGroupBinder : newGroupBinder;
        return binder.validate().isOk() && FieldChecks.isNew(isExistingGroup() ? existingGroup : newGroup,
                () -> creationService.checkNasGroup(getNasGroup()));
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        if (!NO.equals(choice.getValue())) {
            data.getNasGroups().add(getNasGroup());
        }
    }

}
