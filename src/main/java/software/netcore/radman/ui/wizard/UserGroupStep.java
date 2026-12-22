package software.netcore.radman.ui.wizard;

import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.ui.component.wizard.WizardStep;
import software.netcore.radman.ui.view.user_groups.widget.UserGroupsForm;

/**
 * @since v. 1.1.0
 */
class UserGroupStep extends WizardStep<NewEntityDto> {

    private final EntityCreationService creationService;
    private final UserGroupsForm form = new UserGroupsForm();

    UserGroupStep(EntityCreationService creationService) {
        super("Create Radius group");
        this.creationService = creationService;
        form.setBean(new RadiusGroupDto());
        add(form);
    }

    @Override
    protected boolean isValid() {
        return form.isValid() && FieldChecks.isNew(form.getName(),
                () -> creationService.checkGroupName(form.getBean().getName()));
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        data.getGroups().add(form.getBean());
    }

}
