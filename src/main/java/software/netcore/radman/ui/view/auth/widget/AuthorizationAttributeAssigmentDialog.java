package software.netcore.radman.ui.view.auth.widget;

import com.vaadin.flow.component.combobox.ComboBox;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.attribute.dto.AuthorizationAttributeDto;
import software.netcore.radman.buisness.service.auth.AuthService;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.ui.CreationListener;
import software.netcore.radman.ui.component.EntityComboBoxes;

public class AuthorizationAttributeAssigmentDialog
        extends AttributeAssignmentDialog<AuthorizationDto, AuthorizationAttributeDto> {

    private final AuthService authService;
    private final AttributeService attributeService;

    public AuthorizationAttributeAssigmentDialog(AuthService authService,
                                                 AttributeService attributeService,
                                                 RadiusUserService userService,
                                                 CreationListener<Void> creationListener) {
        super(userService, creationListener);
        this.authService = authService;
        this.attributeService = attributeService;
    }

    @Override
    String getDialogTitle() {
        return "Assign authorization attribute";
    }

    @Override
    Class<AuthorizationDto> getClazz() {
        return AuthorizationDto.class;
    }

    @Override
    AuthorizationDto getNewBeanInstance() {
        return new AuthorizationDto();
    }

    @Override
    ComboBox<AuthorizationAttributeDto> getAttributeComboBox() {
        return EntityComboBoxes.authorizationAttributes(attributeService);
    }

    @Override
    void assignAuth(AuthorizationDto authDto) {
        authService.createAuthorization(authDto);
    }

}
