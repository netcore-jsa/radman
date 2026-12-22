package software.netcore.radman.ui.wizard;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.spring.annotation.SpringComponent;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.entity.dto.NewEntityDto;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.ui.component.EntityComboBoxes;
import software.netcore.radman.ui.component.wizard.Wizard;
import software.netcore.radman.ui.component.wizard.WizardStep;

import java.util.List;

import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;

/**
 * Creates a NAS, NAS group, user, user group or attribute, together with what usually goes with it. Reloads the page
 * after that, so that it shows the new data.
 *
 * @since v. 1.0.3
 */
@SpringComponent
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class NewEntityWizard extends Wizard<NewEntityDto> {

    private final NasService nasService;
    private final RadiusUserService userService;
    private final AttributeService attributeService;
    private final EntityCreationService creationService;

    public NewEntityWizard(NasService nasService, RadiusUserService userService, AttributeService attributeService,
                           EntityCreationService creationService) {
        super(NewEntityDto::new, entity -> {
            creationService.create(entity);
            UI.getCurrent().getPage().reload();
        });
        this.nasService = nasService;
        this.userService = userService;
        this.attributeService = attributeService;
        this.creationService = creationService;
        setFirstStep(new EntityTypeStep(type -> setFollowingSteps(stepsFor(type))));
    }

    private List<WizardStep<NewEntityDto>> stepsFor(EntityType type) {
        switch (type) {
            case NAS:
                return asList(new NasStep(creationService), new NasToGroupStep(nasService, creationService));
            case NAS_GROUP:
                return singletonList(new NasGroupStep(nasService, creationService));
            case USER:
                return asList(new UserStep(creationService), new GroupsOfUserStep(userService, creationService),
                        new AttributesOfUserStep(attributeService, creationService));
            case USER_GROUP:
                return asList(new UserGroupStep(creationService), new UsersOfGroupStep(userService, creationService));
            case ATTRIBUTE:
                return asList(new AttributeStep(creationService),
                        new AttributeAssignmentStep<>("Add to user", AuthTarget.RADIUS_USER,
                                EntityComboBoxes.users(userService), creationService),
                        new AttributeAssignmentStep<>("Add to group", AuthTarget.RADIUS_GROUP,
                                EntityComboBoxes.groups(userService), creationService));
            default:
                throw new IllegalArgumentException(type.name());
        }
    }

}
