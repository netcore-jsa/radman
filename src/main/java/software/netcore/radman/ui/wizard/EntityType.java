package software.netcore.radman.ui.wizard;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * What the wizard can create.
 *
 * @since v. 1.1.0
 */
@Getter
@RequiredArgsConstructor
enum EntityType {

    NAS("NAS"),
    NAS_GROUP("NAS group"),
    USER("User"),
    USER_GROUP("User group"),
    ATTRIBUTE("Attribute");

    private final String caption;

}
