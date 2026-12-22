package software.netcore.radman.ui.wizard;

import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.ui.component.wizard.WizardStep;
import software.netcore.radman.ui.view.radius_users.widget.RadiusUserForm;

/**
 * @since v. 1.0.3
 */
class UserStep extends WizardStep<NewEntityDto> {

    private final EntityCreationService creationService;
    private final RadiusUserForm form = new RadiusUserForm();

    UserStep(EntityCreationService creationService) {
        super("Create Radius user");
        this.creationService = creationService;
        form.setBean(new RadiusUserDto());
        add(form);
    }

    @Override
    protected boolean isValid() {
        return form.isValid() && FieldChecks.isNew(form.getUsername(),
                () -> creationService.checkUsername(form.getBean().getUsername()));
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        data.setUser(form.getBean());
    }

}
