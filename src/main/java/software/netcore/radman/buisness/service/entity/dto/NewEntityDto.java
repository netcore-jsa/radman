package software.netcore.radman.buisness.service.entity.dto;

import lombok.Getter;
import lombok.Setter;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthenticationDto;
import software.netcore.radman.buisness.service.auth.dto.AuthorizationDto;
import software.netcore.radman.buisness.service.nas.dto.NasDto;
import software.netcore.radman.buisness.service.nas.dto.NasGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusGroupDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserDto;
import software.netcore.radman.buisness.service.user.radius.dto.RadiusUserToGroupDto;

import javax.validation.Valid;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything the "Add" wizard creates in one go. Whatever is not wanted stays {@code null} or empty.
 *
 * @since v. 1.0.3
 */
@Getter
@Setter
public class NewEntityDto {

    @Valid
    private NasDto nas;

    /** One entry per NAS and group. */
    @Valid
    private List<NasGroupDto> nasGroups = new ArrayList<>();

    @Valid
    private RadiusUserDto user;

    @Valid
    private List<RadiusGroupDto> groups = new ArrayList<>();

    @Valid
    private List<RadiusUserToGroupDto> memberships = new ArrayList<>();

    /** Either an authentication or an authorization attribute. */
    @Valid
    private AttributeDto attribute;

    @Valid
    private List<AuthenticationDto> authentications = new ArrayList<>();

    @Valid
    private List<AuthorizationDto> authorizations = new ArrayList<>();

}
