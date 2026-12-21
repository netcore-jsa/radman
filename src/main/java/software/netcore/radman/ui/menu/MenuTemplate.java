package software.netcore.radman.ui.menu;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.HtmlImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.page.BodySize;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.component.page.Viewport;
import com.vaadin.flow.component.polymertemplate.EventHandler;
import com.vaadin.flow.component.polymertemplate.Id;
import com.vaadin.flow.component.polymertemplate.PolymerTemplate;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.dom.ElementFactory;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.templatemodel.TemplateModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.security.core.context.SecurityContextHolder;
import software.netcore.radman.buisness.exception.DuplicityException;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.auth.AuthService;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.buisness.service.security.SecurityService;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;
import software.netcore.radman.ui.component.wizard.Wizard;
import software.netcore.radman.ui.component.wizard.demo.IntroductionStep;
import software.netcore.radman.ui.component.wizard.demo.NewEntityWizardDataStorage;
import software.netcore.radman.ui.view.AccountingView;
import software.netcore.radman.ui.view.NasGroupsView;
import software.netcore.radman.ui.view.attributes.AttributesView;
import software.netcore.radman.ui.view.auth.AuthView;
import software.netcore.radman.ui.view.nas.NasView;
import software.netcore.radman.ui.view.radius_users.UsersView;
import software.netcore.radman.ui.view.system_users.SystemUsersView;
import software.netcore.radman.ui.view.user_groups.UserGroupsView;
import software.netcore.radman.ui.view.user_to_group.UserToGroupView;

import javax.transaction.Transactional;
import java.util.Objects;

/**
 * @since v. 1.0.0
 */
@Push
@Slf4j
@Tag("menu-layout")
@HtmlImport("src/MenuLayout.html")
@BodySize(height = "100vh", width = "100vw")
@Viewport("width=device-width, minimum-scale=1.0, initial-scale=1.0, user-scalable=yes")
public class MenuTemplate extends PolymerTemplate<MenuTemplate.MenuTemplateModel> implements RouterLayout {

    private static final long serialVersionUID = 2660673607800096107L;

    private final static String SELECTED_CLASS_NAME = "selected";

    @Autowired
    private NasService nasService;
    @Autowired
    private AuthService authService;
    @Autowired
    private AttributeService attributeService;
    @Autowired
    private RadiusUserService radiusUserService;
    @Autowired
    private SecurityService securityService;

    public interface MenuTemplateModel extends TemplateModel {

        void setVersion(String version);

    }

    @Id("page-nav-links")
    private Element linksContainer;

    public MenuTemplate(BuildProperties buildProperties) {
        getModel().setVersion(buildProperties.getVersion());

        addCategoryName("RadMan");
        addNavigation(UsersView.class, "Users");
        addNavigation(UserGroupsView.class, "User groups");
        addNavigation(AttributesView.class, "Attributes");
        addSeparator();
        addCategoryName("Radius");
        addNavigation(NasView.class, "NAS");
        addNavigation(NasGroupsView.class, "NAS groups");
        addNavigation(AuthView.class, "Auth (AA)");
        addNavigation(AccountingView.class, "Accounting");
        addNavigation(UserToGroupView.class, "User/Group");
        addSeparator();
        addCategoryName("System");
        addNavigation(SystemUsersView.class, "System users");
    }

    private void addNavigation(Class<? extends Component> navigationTarget, String name) {
        Element li = ElementFactory.createListItem();
        RouterLink routerLink = new RouterLink(name, navigationTarget);
        routerLink.getClassNames().add("button");
        linksContainer.appendChild(li.appendChild(routerLink.getElement()));
        routerLink.setHighlightCondition((r, event) -> Objects.equals(r.getHref(), event.getLocation().getPath()));
        routerLink.setHighlightAction((r, highlight) -> {
            if (highlight) {
                routerLink.getElement().getClassList().add(SELECTED_CLASS_NAME);
            } else {
                routerLink.getElement().getClassList().remove(SELECTED_CLASS_NAME);
            }
        });
    }

    private void addCategoryName(String name) {
        Element li = ElementFactory.createListItem();
        Element span = new Span(name).getElement();
        span.getClassList().add("category");
        li.appendChild(span);
        linksContainer.appendChild(li);
    }

    private void addSeparator() {
        Element li = ElementFactory.createListItem();
        Div div = new Div();
        div.getClassNames().add("separator");
        li.appendChild(div.getElement());
        linksContainer.appendChild(li);
    }

    @EventHandler
    private void logout() {
        SecurityContextHolder.clearContext();
        UI ui = UI.getCurrent();
        ui.getSession().getSession().invalidate();
        ui.getSession().close();
        ui.getPage().reload();
    }

    /**
     * Opens the wizard for new entities. It is not finished, so nobody may reach it: MenuLayout.html does not show its
     * button, and without {@link EventHandler} a client cannot call this method.
     */
    private void add() {
        Wizard<NewEntityWizardDataStorage> additionWizard = new Wizard<>(
                Wizard.Configuration.<NewEntityWizardDataStorage>builder()
                        .title("New entity wizard")
                        .maxWidth("550px")
                        .build(),
                this::saveNewEntityWizardData,
                new NewEntityWizardDataStorage());

        additionWizard.getSteps().add(
                new IntroductionStep(nasService,
                        authService,
                        attributeService,
                        radiusUserService,
                        securityService,
                        additionWizard.getSteps()));
        additionWizard.displayFirstStep();

        additionWizard.open();
    }

    @Transactional
    void saveNewEntityWizardData(NewEntityWizardDataStorage dataStorage) {
        if (Objects.nonNull(dataStorage.getNasDto())) {
            nasService.createNas(dataStorage.getNasDto());
        }

        if (!dataStorage.getNasGroupDtos().isEmpty()) {
            for (NasGroupDto dto : dataStorage.getNasGroupDtos()) {
                nasService.createNasGroup(dto);
            }
        }

        if (Objects.nonNull(dataStorage.getRadiusUserDto())) {
            radiusUserService.createRadiusUser(dataStorage.getRadiusUserDto());
        }

        if (Objects.nonNull(dataStorage.getRadiusGroupDtos())) {
            for (RadiusGroupDto dto : dataStorage.getRadiusGroupDtos()) {
                radiusUserService.createRadiusUsersGroup(dto);
            }
        }

        if (!dataStorage.getRadiusUserToGroupDtos().isEmpty()) {
            for (RadiusUserToGroupDto dto : dataStorage.getRadiusUserToGroupDtos()) {
                try {
                    radiusUserService.addRadiusUserToGroup(dto);
                } catch (DuplicityException e) {
                    log.warn("Failed to add radius user to a group. Reason = '{}'", e.getMessage());
                }
            }
        }

        if (Objects.nonNull(dataStorage.getAuthenticationAttributeDto())) {
            attributeService.createAuthenticationAttribute(dataStorage.getAuthenticationAttributeDto());
        }

        if (Objects.nonNull(dataStorage.getAuthorizationAttributeDto())) {
            attributeService.createAuthorizationAttribute(dataStorage.getAuthorizationAttributeDto());
        }

        if (!dataStorage.getAuthenticationDto().isEmpty()) {
            for (AuthenticationDto dto : dataStorage.getAuthenticationDto()) {
                authService.createAuthentication(dto);
            }
        }

        if (!dataStorage.getAuthorizationDto().isEmpty()) {
            for (AuthorizationDto dto : dataStorage.getAuthorizationDto()) {
                authService.createAuthorization(dto);
            }
        }
    }

}
