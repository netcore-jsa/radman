package software.netcore.radman.security;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;
import software.netcore.radman.ui.menu.MenuTemplate;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stands for a view that somebody adds later without thinking of security: it asks for no role and does its work in the
 * constructor.
 */
@Route(value = "test-probe", layout = MenuTemplate.class)
public class ProbeView extends Div {

    static final AtomicInteger INSTANCES = new AtomicInteger();

    public ProbeView() {
        super();
        setText("probe content");
        INSTANCES.incrementAndGet();
    }

}
