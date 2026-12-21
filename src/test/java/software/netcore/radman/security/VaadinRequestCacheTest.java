package software.netcore.radman.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.savedrequest.SavedRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The request cache together with the matcher that tells Vaadin's internal requests from page requests.
 */
class VaadinRequestCacheTest {

    private final VaadinRequestCache cache = new VaadinRequestCache();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/users");

    @Test
    void pageRequestIsRemembered() {
        assertThat(VaadinRequestMatcher.matches(request)).isFalse();
        assertThat(save().getRedirectUrl()).isEqualTo("http://localhost/users");
    }

    @ParameterizedTest
    @ValueSource(strings = {"uidl", "heartbeat", "push"})
    void internalRequestIsNotRemembered(String type) {
        request.addParameter("v-r", type);

        assertThat(VaadinRequestMatcher.matches(request)).isTrue();
        assertThat(save()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "other", "UIDL"})
    void requestOfUnknownTypeIsAnOrdinaryRequest(String type) {
        request.addParameter("v-r", type);

        assertThat(VaadinRequestMatcher.matches(request)).isFalse();
        assertThat(save()).isNotNull();
    }

    private SavedRequest save() {
        cache.saveRequest(request, new MockHttpServletResponse());
        return cache.getRequest(request, new MockHttpServletResponse());
    }

}
