package software.netcore.radman.ui.wizard;

import lombok.Value;
import software.netcore.radman.buisness.service.attribute.dto.AttributeDto;
import software.netcore.radman.buisness.service.auth.dto.AuthDto;
import software.netcore.radman.buisness.service.auth.dto.AuthTarget;
import software.netcore.radman.buisness.service.auth.dto.RadiusOp;

/**
 * An attribute with the value it is to get for a user or group.
 *
 * @since v. 1.1.0
 */
@Value
class Assignment {

    private final AttributeDto attribute;
    private final RadiusOp operation;
    private final String value;

    /**
     * The value as it may be shown: sensitive ones as on the "Auth (AA)" screen, one asterisk per character.
     */
    String getShownValue() {
        return attribute.isSensitiveData() ? value.replaceAll(".", "*") : value;
    }

    <T extends AuthDto> T writeTo(T dto, AuthTarget target, String name) {
        dto.setAuthTarget(target);
        dto.setName(name);
        dto.setAttribute(attribute.getName());
        dto.setOp(operation);
        dto.setValue(value);
        return dto;
    }

}
