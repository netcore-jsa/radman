package software.netcore.radman.ui.support;

import com.vaadin.flow.server.BootstrapPageResponse;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Sets the theme that the user has chosen in the menu before a page is painted, on every page, also the login page.
 *
 * @since v. 1.1.0
 */
@Component
public class ThemeInitializer implements VaadinServiceInitListener {

    private static final long serialVersionUID = -2137385066284563127L;

    private final String head = read("theme-head.html");

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.addBootstrapListener(this::addToHead);
    }

    private void addToHead(BootstrapPageResponse response) {
        Element documentHead = response.getDocument().head();
        // In front of everything that the browser would have to load first
        Element first = documentHead.selectFirst("link, script, style");
        int index = first == null ? documentHead.childNodeSize() : first.siblingIndex();
        documentHead.insertChildren(index, Parser.parseFragment(head, documentHead, ""));
    }

    private static String read(String resource) {
        try {
            return StreamUtils.copyToString(new ClassPathResource(resource).getInputStream(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

}
