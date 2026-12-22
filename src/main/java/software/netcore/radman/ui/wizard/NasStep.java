package software.netcore.radman.ui.wizard;

import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.ui.component.wizard.WizardStep;
import software.netcore.radman.ui.view.nas.widget.NasForm;

/**
 * @since v. 1.0.3
 */
class NasStep extends WizardStep<NewEntityDto> {

    private final EntityCreationService creationService;
    private final NasForm form = new NasForm();

    NasStep(EntityCreationService creationService) {
        super("Create NAS");
        this.creationService = creationService;
        form.setBean(new NasDto());
        add(form);
    }

    @Override
    protected boolean isValid() {
        return form.isValid() && FieldChecks.isNew(form.getName(),
                () -> creationService.checkNasName(form.getBean().getNasName()));
    }

    @Override
    protected void writeTo(NewEntityDto data) {
        data.setNas(form.getBean());
    }

}
