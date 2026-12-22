package software.netcore.radman.browser.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.openqa.selenium.Cookie;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptException;
import org.openqa.selenium.Keys;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.ScriptTimeoutException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Headless Chrome, started once per JVM and shared by all browser tests in it.
 */
public final class Chrome {

    public static final String CHROME_PROPERTY = "radman.browser.chrome";
    public static final String CHROMEDRIVER_PROPERTY = "radman.browser.chromedriver";

    private static final long TIMEOUT_MILLIS = 10_000;
    private static final long POLL_MILLIS = 25;

    private static Chrome instance;

    private final ChromeDriverService service;
    private final ChromeDriver driver;
    private final String domFunctions;

    private Chrome() {
        File chrome = executable(CHROME_PROPERTY);
        File chromedriver = executable(CHROMEDRIVER_PROPERTY);
        ChromeOptions options = new ChromeOptions();
        options.setBinary(chrome);
        options.addArguments("--headless=new", "--window-size=1600,1200", "--lang=en-US");
        // The question whether to save a password would take the keyboard away from the page.
        Map<String, Object> preferences = new HashMap<>();
        preferences.put("credentials_enable_service", false);
        preferences.put("profile.password_manager_enabled", false);
        preferences.put("profile.password_manager_leak_detection", false);
        options.setExperimentalOption("prefs", preferences);
        service = new ChromeDriverService.Builder()
                .usingDriverExecutable(chromedriver).usingAnyFreePort().withSilent(true).build();
        driver = new ChromeDriver(service, options);
        driver.manage().timeouts().setScriptTimeout(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        Runtime.getRuntime().addShutdownHook(new Thread(driver::quit));
        try {
            domFunctions = StreamUtils.copyToString(new ClassPathResource("browser/dom.js").getInputStream(),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * @throws IllegalStateException if the paths of Chrome and ChromeDriver are not configured
     */
    public static synchronized Chrome get() {
        if (instance == null) {
            instance = new Chrome();
        }
        return instance;
    }

    private static File executable(String property) {
        String path = System.getProperty(property);
        if (path == null || path.isEmpty()) {
            throw new IllegalStateException("Browser tests need Chrome and a ChromeDriver of the same version. Set -D"
                    + CHROME_PROPERTY + "=<path> and -D" + CHROMEDRIVER_PROPERTY + "=<path>. Missing: " + property);
        }
        File file = new File(path);
        if (!file.canExecute()) {
            throw new IllegalStateException("-D" + property + " is not an executable file: " + path);
        }
        return file;
    }

    /**
     * Opens a page and waits until Vaadin has rendered it.
     */
    public void open(String url) {
        driver.get(url);
        settle();
    }

    /**
     * Leaves the application and replaces the session of the browser.
     *
     * @param blankUrl      an address of the application that does not run Vaadin
     * @param sessionCookie session to continue with, or {@code null} for an anonymous visitor
     */
    public void switchSession(String blankUrl, String sessionCookie) {
        driver.get(blankUrl);
        driver.manage().deleteAllCookies();
        if (sessionCookie != null) {
            driver.manage().addCookie(new Cookie("JSESSIONID", sessionCookie));
        }
    }

    /**
     * Sends a command of the Chrome DevTools Protocol, for what WebDriver cannot do. This version of Selenium has no
     * method for it.
     *
     * @return the result of the command
     */
    public Map<?, ?> devTools(String command, Map<String, ?> parameters) {
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(service.getUrl(),
                    "/session/" + driver.getSessionId() + "/goog/cdp/execute").openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            Map<String, Object> body = new HashMap<>();
            body.put("cmd", command);
            body.put("params", parameters);
            try (OutputStream out = connection.getOutputStream()) {
                new ObjectMapper().writeValue(out, body);
            }
            try (InputStream in = connection.getInputStream()) {
                return (Map<?, ?>) new ObjectMapper().readValue(in, Map.class).get("value");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Sets the size of the browser window. It is 1600 x 1200 at the start.
     */
    public void resize(int width, int height) {
        driver.manage().window().setSize(new Dimension(width, height));
    }

    public String url() {
        return driver.getCurrentUrl();
    }

    public String title() {
        return driver.getTitle();
    }

    byte[] screenshot() {
        return driver.getScreenshotAs(OutputType.BYTES);
    }

    /**
     * Runs a script that can use the functions of dom.js. Repeats it while it fails, because what it looks for may not
     * be rendered yet.
     */
    @SuppressWarnings("unchecked")
    public <T> T js(String script, Object... arguments) {
        return (T) retry(() -> driver.executeScript(domFunctions + script, arguments));
    }

    /**
     * Waits until the client has sent everything to the server and has processed the answer.
     */
    public void settle() {
        retry(() -> driver.executeAsyncScript(domFunctions
                + "const done = arguments[arguments.length - 1];"
                + "let idle = 0;"
                + "const check = () => {"
                + "  idle = flowIsIdle() ? idle + 1 : 0;"
                + "  if (idle >= 3) { done(); } else { setTimeout(check, 10); }"
                + "};"
                + "check();"));
    }

    /**
     * Waits until the script finds an element that can be clicked, clicks it and waits for the server.
     */
    public void click(String script, Object... arguments) {
        retry(() -> {
            element(script, arguments).click();
            return null;
        });
        settle();
    }

    /**
     * Moves the mouse over the element found by the script and leaves it there.
     */
    public void hover(String script, Object... arguments) {
        retry(() -> {
            new Actions(driver).moveToElement(element(script, arguments)).perform();
            return null;
        });
    }

    /**
     * Double-clicks the element found by the script and waits for the server. The second click comes after a moment, as
     * from a human, so the server has often answered the first one by then.
     */
    void doubleClick(String script, Object... arguments) {
        retry(() -> {
            new Actions(driver).moveToElement(element(script, arguments)).click().pause(200).click().perform();
            return null;
        });
        settle();
    }

    /**
     * Clicks the element found by the script a few pixels right of its left edge, and waits for the server.
     */
    void clickNearLeftEdge(String script, Object... arguments) {
        retry(() -> {
            WebElement element = element(script, arguments);
            int fromCentre = 4 - element.getSize().getWidth() / 2;
            new Actions(driver).moveToElement(element).moveByOffset(fromCentre, 0).click().perform();
            return null;
        });
        settle();
    }

    /**
     * Presses the mouse button on the element found by the script, moves to the right and releases it.
     */
    void drag(String script, int pixels, Object... arguments) {
        retry(() -> {
            new Actions(driver).moveToElement(element(script, arguments))
                    .clickAndHold().moveByOffset(pixels, 0).release().perform();
            return null;
        });
        settle();
    }

    /**
     * Sends keys to the element found by the script.
     */
    public void type(String script, CharSequence keys, Object... arguments) {
        retry(() -> element(script, arguments)).sendKeys(keys);
        settle();
    }

    /**
     * Replaces the text of the input found by the script, keystroke by keystroke.
     */
    void replaceText(String script, String text, Object... arguments) {
        type(script, Keys.chord(Keys.CONTROL, "a") + Keys.BACK_SPACE + text, arguments);
    }

    private WebElement element(String script, Object... arguments) {
        WebElement element = js(script, arguments);
        if (element == null) {
            throw new AssertionError("Not on the page: " + script + " " + Arrays.toString(arguments));
        }
        return element;
    }

    /**
     * Repeats an assertion until it holds. After the time limit its own failure is thrown.
     */
    public void eventually(Runnable assertion) {
        retry(() -> {
            assertion.run();
            return null;
        });
    }

    /**
     * Repeats an action until the page is ready for it.
     */
    <T> T retry(Supplier<T> action) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MILLIS);
        while (true) {
            try {
                return action.get();
            } catch (AssertionError | WebDriverException e) {
                if (!isTemporary(e) || System.nanoTime() > deadline) {
                    throw e;
                }
            }
            try {
                Thread.sleep(POLL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    private static boolean isTemporary(Throwable e) {
        return e instanceof AssertionError
                || e instanceof StaleElementReferenceException
                || e instanceof JavascriptException
                || e instanceof ScriptTimeoutException // also when the page is left while the script runs
                || String.valueOf(e.getMessage()).contains("click intercepted")
                || String.valueOf(e.getMessage()).contains("not interactable");
    }

}
