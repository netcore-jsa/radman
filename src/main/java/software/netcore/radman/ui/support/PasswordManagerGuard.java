package software.netcore.radman.ui.support;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.DataNode;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Puts the script {@code password-managers.js} into every page. It tells browsers and password managers to leave all
 * fields alone, unless a field asks to be filled, as those of the login form do.
 *
 * @since v. 1.1.0
 */
@Component
public class PasswordManagerGuard implements VaadinServiceInitListener {

    private static final long serialVersionUID = -2290146170452374016L;

    private final String script = read("password-managers.js");

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.addBootstrapListener(response -> response.getDocument().head()
                .appendElement("script")
                .appendChild(new DataNode(script)));
    }

    private static String read(String resource) {
        try (InputStream stream = new ClassPathResource(resource).getInputStream()) {
            return StreamUtils.copyToString(stream, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

}
