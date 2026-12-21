package software.netcore.radman.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The HTTP side of one browser: keeps cookies, does not follow redirects, and speaks enough of Vaadin's protocol to
 * drive the page it opened last. It can also send what a real browser never would, which is the point in security tests.
 */
public class Browser {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern SECURITY_KEY = Pattern.compile("\"Vaadin-Security-Key\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern UI_ID = Pattern.compile("\"v-uiId\"\\s*:\\s*(\\d+)");

    /** Ids of node features in Vaadin's protocol. */
    private static final int ELEMENT_PROPERTIES = 1;
    private static final int ELEMENT_CHILDREN = 2;

    private final String baseUrl;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    private String securityKey;
    private String uiId;
    private int messageId;

    public Browser(int port) {
        baseUrl = "http://localhost:" + port;
    }

    public Response get(String path) {
        return send("GET", path, null, null);
    }

    /**
     * Opens a page of the application, which starts a new Vaadin UI. {@link #navigate} and the other calls that a page
     * makes go to that UI.
     */
    public Response open(String path) {
        Response response = get(path);
        assertThat(response.status).as("status of " + path).isEqualTo(200);
        securityKey = find(SECURITY_KEY, response.body);
        uiId = find(UI_ID, response.body);
        messageId = 0;
        return response;
    }

    public Response logIn(String username, String password) {
        return send("POST", "/login", "application/x-www-form-urlencoded",
                "username=" + encode(username) + "&password=" + encode(password));
    }

    /** What a click on a menu link sends: a change of route inside the open page. */
    public Response navigate(String route) {
        ObjectNode event = JSON.createObjectNode();
        event.put("type", "navigation");
        event.put("location", route);
        event.put("link", 1);
        return rpc(event);
    }

    /** Calls a server method that a component publishes to the client. */
    public Response callServer(int node, String method, Object... arguments) {
        ObjectNode event = JSON.createObjectNode();
        event.put("type", "publishedEventHandler");
        event.put("node", node);
        event.put("templateEventMethodName", method);
        event.set("templateEventMethodArgs", JSON.valueToTree(arguments));
        return rpc(event);
    }

    /** A DOM event, such as a click, on a component. */
    public Response event(int node, String type) {
        ObjectNode event = JSON.createObjectNode();
        event.put("type", "event");
        event.put("node", node);
        event.put("event", type);
        event.putObject("data");
        return rpc(event);
    }

    /** The new value of a field, as the client reports it. */
    public Response setProperty(int node, String property, Object value) {
        ObjectNode event = JSON.createObjectNode();
        event.put("type", "mSync");
        event.put("node", node);
        event.put("feature", ELEMENT_PROPERTIES);
        event.put("property", property);
        event.set("value", JSON.valueToTree(value));
        return rpc(event);
    }

    private Response rpc(JsonNode event) {
        ObjectNode message = JSON.createObjectNode();
        message.put("csrfToken", securityKey);
        ArrayNode events = message.putArray("rpc");
        events.add(event);
        message.put("syncId", messageId);
        message.put("clientId", messageId);
        messageId++;
        return send("POST", "/?v-r=uidl&v-uiId=" + uiId, "application/json; charset=UTF-8", message.toString());
    }

    public String cookie(String name) {
        return cookies.get(name);
    }

    private Response send(String method, String path, String contentType, String body) {
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
            connection.setRequestMethod(method);
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(30_000);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) Chrome/79.0.3945.79");
            StringBuilder cookieHeader = new StringBuilder();
            cookies.forEach((name, value) -> cookieHeader.append(name).append('=').append(value).append("; "));
            if (cookieHeader.length() > 0) {
                connection.setRequestProperty("Cookie", cookieHeader.toString());
            }
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", contentType);
                connection.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            }
            int status = connection.getResponseCode();
            List<String> setCookies = connection.getHeaderFields().get("Set-Cookie");
            if (setCookies != null) {
                for (String cookie : setCookies) {
                    String[] nameAndValue = cookie.split(";", 2)[0].split("=", 2);
                    cookies.put(nameAndValue[0], nameAndValue[1]);
                }
            }
            String location = connection.getHeaderField("Location");
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = stream == null ? "" : StreamUtils.copyToString(stream, StandardCharsets.UTF_8);
            return new Response(status, location == null ? null : location.replace(baseUrl, ""), text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String find(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        assertThat(matcher.find()).as("page contains " + pattern).isTrue();
        return matcher.group(1);
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static class Response {

        public final int status;

        /** Target of a redirect, without scheme, host and port. */
        public final String location;

        public final String body;

        Response(int status, String location, String body) {
            this.status = status;
            this.location = location;
            this.body = body;
        }

        /**
         * Components that the response to an RPC call adds to the page, as tag names by node id.
         */
        public Map<Integer, String> addedElements() {
            Map<Integer, String> tags = new HashMap<>();
            for (JsonNode change : uidl().path("changes")) {
                if ("tag".equals(change.path("key").asText())) {
                    tags.put(change.path("node").asInt(), change.path("value").asText());
                }
            }
            return tags;
        }

        public int addedElement(String tag) {
            return addedElements().entrySet().stream().filter(entry -> entry.getValue().equals(tag)).findFirst()
                    .orElseThrow(() -> new AssertionError("No <" + tag + "> in " + body)).getKey();
        }

        /** Node id of the added element whose own text is the given one. */
        public int addedElement(String tag, String text) {
            Map<Integer, String> texts = new HashMap<>();
            for (JsonNode change : uidl().path("changes")) {
                if ("text".equals(change.path("key").asText())) {
                    texts.put(change.path("node").asInt(), change.path("value").asText());
                }
            }
            Map<Integer, String> tags = addedElements();
            for (JsonNode change : uidl().path("changes")) {
                int parent = change.path("node").asInt();
                if (change.path("feat").asInt() == ELEMENT_CHILDREN && tag.equals(tags.get(parent))) {
                    for (JsonNode child : change.path("addNodes")) {
                        if (text.equals(texts.get(child.asInt()))) {
                            return parent;
                        }
                    }
                }
            }
            throw new AssertionError("No <" + tag + "> with text '" + text + "' in " + body);
        }

        public JsonNode uidl() {
            assertThat(status).isEqualTo(200);
            assertThat(body).startsWith("for(;;);");
            try {
                return JSON.readTree(body.substring("for(;;);".length())).get(0);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public String toString() {
            return status + " " + location + " " + body;
        }

    }

}
