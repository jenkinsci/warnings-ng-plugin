package io.jenkins.plugins.analysis.warnings.axivion;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.assertThat;
import static io.jenkins.plugins.analysis.core.assertions.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import edu.hm.hafner.analysis.ParsingException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.http.HttpResponse;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link RemoteAxivionDashboard}.
 */
class RemoteAxivionDashboardTest {
    private static final String USER_AGENT_HEADER = "x-axivion-user-agent";
    private static final String LEGACY_USER_AGENT = "AxivionEclipsePlugin/6.9.2";
    private static final String EMPTY_JSON = "{\"rows\":[]}";

    @Test
    void shouldReturnJsonOnOkResponse() throws IOException {
        try (var server = TestServer.start(exchange -> sendResponse(exchange, 200, EMPTY_JSON))) {
            var dashboard = createDashboard(server.baseUrl());

            assertThat(dashboard.getIssues(AxIssueKind.AV).has("rows")).isTrue();
        }
    }

    @Test
    void shouldFallbackToLegacyUserAgentWhenPrimaryReturnsError() throws IOException {
        var requests = new AtomicInteger();
        try (var server = TestServer.start(fallbackHandler(requests))) {
            var dashboard = createDashboard(server.baseUrl());

            assertThat(dashboard.getIssues(AxIssueKind.AV).has("rows")).isTrue();
            assertThat(requests.get()).isEqualTo(2);
        }
    }

    @Test
    void shouldThrowParsingExceptionWhenFallbackReturnsNonOkStatus() throws IOException {
        try (var server = TestServer.start(exchange -> sendResponse(exchange, 404, "<html>not found</html>"))) {
            var dashboard = createDashboard(server.baseUrl());

            assertThatThrownBy(() -> dashboard.getIssues(AxIssueKind.AV))
                    .isInstanceOf(ParsingException.class)
                    .hasMessageContaining("HTTP 404");
        }
    }

    @Test
    void shouldThrowParsingExceptionWhenResponseHasEmptyBody() throws IOException {
        try (var server = TestServer.start(exchange -> {
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        })) {
            var dashboard = createDashboard(server.baseUrl());

            assertThatThrownBy(() -> dashboard.getIssues(AxIssueKind.AV))
                    .isInstanceOf(ParsingException.class)
                    .hasMessageContaining("Invalid response from dashboard. Json object expected.");
        }
    }

    @Test
    void shouldThrowParsingExceptionWhenResponseHasNoEntity() {
        var dashboard = createDashboard("http://localhost:0");
        var response = mock(HttpResponse.class);

        assertThatThrownBy(() -> dashboard.convertToJson(response))
                .isInstanceOf(ParsingException.class)
                .hasMessageContaining("Response without a json body");
    }

    private static HttpHandler fallbackHandler(final AtomicInteger requests) {
        return exchange -> {
            requests.incrementAndGet();
            var userAgent = exchange.getRequestHeaders().getFirst(USER_AGENT_HEADER);
            if (LEGACY_USER_AGENT.equals(userAgent)) {
                sendResponse(exchange, 200, EMPTY_JSON);
            } else {
                sendResponse(exchange, 400, "<html>unsupported client</html>");
            }
        };
    }

    private static RemoteAxivionDashboard createDashboard(final String projectUrl) {
        return new RemoteAxivionDashboard(projectUrl, new UsernamePasswordCredentials("user", "secret"), "");
    }

    private static void sendResponse(final HttpExchange exchange, final int statusCode, final String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static final class TestServer implements AutoCloseable {
        private final HttpServer server;

        private TestServer(final HttpServer server) {
            this.server = server;
        }

        static TestServer start(final HttpHandler handler) throws IOException {
            var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/issues", handler);
            server.start();
            return new TestServer(server);
        }

        String baseUrl() {
            return "http://"
                    + InetAddress.getLoopbackAddress().getHostName()
                    + ":"
                    + server.getAddress().getPort();
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
