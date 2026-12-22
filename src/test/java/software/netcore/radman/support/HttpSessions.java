package software.netcore.radman.support;

import javax.servlet.http.HttpSession;
import javax.servlet.http.HttpSessionEvent;
import javax.servlet.http.HttpSessionListener;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Knows the server's HTTP sessions, so that a test can let them expire without waiting for half an hour.
 */
public class HttpSessions implements HttpSessionListener {

    private final Set<HttpSession> sessions = ConcurrentHashMap.newKeySet();

    @Override
    public void sessionCreated(HttpSessionEvent event) {
        sessions.add(event.getSession());
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        sessions.remove(event.getSession());
    }

    /** Waits for just over a second, the shortest timeout a servlet container knows. */
    public void expireAll() throws InterruptedException {
        sessions.forEach(session -> session.setMaxInactiveInterval(1));
        Thread.sleep(1_200);
    }

}
