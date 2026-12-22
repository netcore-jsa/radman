package software.netcore.radman.buisness.service.entity.conf;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.netcore.radman.buisness.service.attribute.AttributeService;
import software.netcore.radman.buisness.service.auth.AuthService;
import software.netcore.radman.buisness.service.entity.EntityCreationService;
import software.netcore.radman.buisness.service.nas.NasService;
import software.netcore.radman.buisness.service.security.SecurityService;
import software.netcore.radman.buisness.service.user.radius.RadiusUserService;
import software.netcore.radman.data.radius.repo.RadUserGroupRepo;

import javax.validation.Validator;

/**
 * @since v. 1.1.0
 */
@Configuration
@RequiredArgsConstructor
public class EntityCreationServiceConfiguration {

    private final NasService nasService;
    private final RadiusUserService radiusUserService;
    private final AttributeService attributeService;
    private final AuthService authService;
    private final SecurityService securityService;
    private final RadUserGroupRepo radUserGroupRepo;
    private final Validator validator;

    @Bean
    EntityCreationService entityCreationService() {
        return new EntityCreationService(nasService, radiusUserService, attributeService, authService, securityService,
                radUserGroupRepo, validator);
    }

}
