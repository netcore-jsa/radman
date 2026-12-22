package software.netcore.radman.browser.support;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Collects what the application logs. Vaadin only logs an exception thrown by a listener, the page shows nothing, so
 * this is the way to notice it.
 */
public class ErrorLog extends AppenderBase<ILoggingEvent> {

    private static final String FAILED_STATEMENTS = "org.hibernate.engine.jdbc.spi.SqlExceptionHelper";

    private final List<ILoggingEvent> events = new CopyOnWriteArrayList<>();

    /**
     * Starts collecting. Spring Boot removes foreign appenders when a context starts, so call this afterwards.
     */
    public static ErrorLog attach() {
        Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        ErrorLog log = new ErrorLog();
        log.setContext(root.getLoggerContext());
        log.start();
        root.addAppender(log);
        return log;
    }

    public void detach() {
        ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).detachAppender(this);
    }

    @Override
    protected void append(ILoggingEvent event) {
        event.prepareForDeferredProcessing();
        events.add(event);
    }

    public List<String> messages() {
        return events.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.toList());
    }

    /**
     * Everything of level ERROR, with stack traces, except failed SQL statements. RadMan relies on some of those, such
     * as the violation of a unique constraint, and reports the exception that follows in its own way.
     */
    public List<String> errors() {
        return events.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.ERROR))
                .filter(event -> !event.getLoggerName().equals(FAILED_STATEMENTS))
                .map(event -> event.getFormattedMessage() + "\n" + ThrowableProxyUtil.asString(event.getThrowableProxy()))
                .collect(Collectors.toList());
    }

}
