package org.kiwiproject.dropwizard.jakarta.xml.ws.example;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.dropwizard.testing.ConfigOverride;
import io.dropwizard.testing.ResourceHelpers;
import io.dropwizard.testing.junit5.DropwizardAppExtension;
import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

@DisplayName("JakartaXmlWsExampleApplication")
@ExtendWith(DropwizardExtensionsSupport.class)
class JakartaXmlWsExampleApplicationTest {

    private static final String DEFAULT_NAMESPACE =
            "http://ws.example.ws.xml.jakarta.dropwizard.kiwiproject.org/";
    private static final String JAVA_FIRST_NAMESPACE =
            "http://org.kiwiproject.dropwizard.example/JavaFirstService";
    private static final String WSDL_FIRST_NAMESPACE =
            "http://org.kiwiproject.dropwizard.jakarta.xml.ws.example.ws/WsdlFirstService";

    private static final Pattern ID_ELEMENT = Pattern.compile("<id>(\\d+)</id>");

    private static final int PORT = findFreePort();
    private static final String BASE_URL = "http://localhost:" + PORT;
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    static final DropwizardAppExtension<JakartaXmlWsExampleConfiguration> APP = new DropwizardAppExtension<>(
            JakartaXmlWsExampleApplication.class,
            ResourceHelpers.resourceFilePath("test-config.yaml"),
            ConfigOverride.config("server.applicationConnectors[0].port", String.valueOf(PORT)),
            ConfigOverride.config("clientBaseUrl", BASE_URL));

    @Nested
    class RestResources {

        @ParameterizedTest
        @CsvSource(textBlock = """
                /wsdlfirstclient, 'Echo response: echo value at '
                /mtomclient,      'Hello response: Hello, test at '
                /javafirstclient, 'Hello from the protected service!; principal: johndoe at '
                """)
        void shouldInvokeSoapService(String path, String expectedPrefix) {
            var response = get(path);

            assertAll(
                    () -> assertThat(response.statusCode()).isEqualTo(200),
                    () -> assertThat(response.headers().firstValue("Content-Type"))
                            .hasValueSatisfying(contentType -> assertThat(contentType).startsWith("text/plain")),
                    () -> assertThat(response.body()).startsWith(expectedPrefix)
            );
        }
    }

    @Nested
    class SimpleSoapService {

        @ParameterizedTest
        @ValueSource(strings = { "/soap/simple", "/api2/simple" })
        void shouldEcho(String path) {
            var response = soap(path, DEFAULT_NAMESPACE, "<n:echo><arg0>howdy</arg0></n:echo>");

            assertAll(
                    () -> assertThat(response.statusCode()).isEqualTo(200),
                    () -> assertThat(response.body()).contains("<return>howdy</return>")
            );
        }
    }

    @Nested
    class JavaFirstSoapService {

        private static final String ECHO = "<n:Echo><EchoParameter>howdy</EchoParameter></n:Echo>";

        @Test
        void shouldEchoWithPrincipal_WhenCredentialsAreValid() {
            var response = soap("/soap/javafirst", JAVA_FIRST_NAMESPACE, ECHO, "janedoe", "secret");

            assertAll(
                    () -> assertThat(response.statusCode()).isEqualTo(200),
                    () -> assertThat(response.body()).contains("howdy; principal: janedoe at ")
            );
        }

        @Test
        void shouldReturnUnauthorized_WhenPasswordIsWrong() {
            var response = soap("/soap/javafirst", JAVA_FIRST_NAMESPACE, ECHO, "janedoe", "wrong");

            assertThat(response.statusCode()).isEqualTo(401);
        }

        @Test
        void shouldReturnUnauthorized_WhenNoCredentials() {
            var response = soap("/soap/javafirst", JAVA_FIRST_NAMESPACE, ECHO);

            assertThat(response.statusCode()).isEqualTo(401);
        }

        @Test
        void shouldReturnFault_WhenParameterIsBlank() {
            var response = soap("/soap/javafirst", JAVA_FIRST_NAMESPACE,
                    "<n:Echo><EchoParameter> </EchoParameter></n:Echo>", "janedoe", "secret");

            assertAll(
                    () -> assertThat(response.statusCode()).isEqualTo(500),
                    () -> assertThat(response.body()).contains("Invalid parameter")
            );
        }
    }

    @Nested
    class WsdlFirstSoapService {

        @Test
        void shouldEchoWithoutBlocking() {
            var response = soap("/soap/wsdlfirst", WSDL_FIRST_NAMESPACE,
                    "<n:NonBlockingEcho><value>howdy</value></n:NonBlockingEcho>");

            assertAll(
                    () -> assertThat(response.statusCode()).isEqualTo(200),
                    () -> assertThat(response.body()).contains("Non-blocking: howdy")
            );
        }
    }

    @Nested
    class HibernateSoapService {

        @ParameterizedTest
        @ValueSource(strings = { "/soap/hibernate", "/api2/hibernate" })
        void shouldCreateAndFindPeople(String path) {
            var createResponse = soap(path, DEFAULT_NAMESPACE, """
                    <n:createPerson>
                      <arg0><fullName>Ann Smith</fullName><jobTitle>Developer</jobTitle></arg0>
                    </n:createPerson>""");

            assertAll(
                    () -> assertThat(createResponse.statusCode()).isEqualTo(200),
                    () -> assertThat(createResponse.body()).contains("<fullName>Ann Smith</fullName>")
            );

            var id = extractId(createResponse.body());

            var getResponse = soap(path, DEFAULT_NAMESPACE, "<n:getPerson><arg0>" + id + "</arg0></n:getPerson>");

            assertAll(
                    () -> assertThat(getResponse.statusCode()).isEqualTo(200),
                    () -> assertThat(getResponse.body()).contains("<id>" + id + "</id>", "<jobTitle>Developer</jobTitle>")
            );

            var listResponse = soap(path, DEFAULT_NAMESPACE, "<n:getPersons/>");

            assertAll(
                    () -> assertThat(listResponse.statusCode()).isEqualTo(200),
                    () -> assertThat(listResponse.body()).contains("<id>" + id + "</id>")
            );
        }

        @Test
        void shouldReturnFault_WhenPersonDoesNotExist() {
            var response = soap("/soap/hibernate", DEFAULT_NAMESPACE, "<n:getPerson><arg0>999999</arg0></n:getPerson>");

            assertAll(
                    () -> assertThat(response.statusCode()).isEqualTo(500),
                    () -> assertThat(response.body()).contains("Person with id 999999 not found")
            );
        }

        @Test
        void shouldReturnFault_WhenPersonIsInvalid() {
            var response = soap("/soap/hibernate", DEFAULT_NAMESPACE,
                    "<n:createPerson><arg0><jobTitle>Developer</jobTitle></arg0></n:createPerson>");

            assertAll(
                    () -> assertThat(response.statusCode()).isEqualTo(500),
                    () -> assertThat(response.body()).contains("fullName")
            );
        }
    }

    private static String extractId(String xml) {
        var matcher = ID_ELEMENT.matcher(xml);
        assertThat(matcher.find()).describedAs("id element in: %s", xml).isTrue();
        return matcher.group(1);
    }

    private static int findFreePort() {
        try (var socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static HttpResponse<String> get(String path) {
        return send(HttpRequest.newBuilder(URI.create(BASE_URL + path)).build());
    }

    private static HttpResponse<String> soap(String path, String namespace, String body) {
        return send(soapRequest(path, namespace, body).build());
    }

    private static HttpResponse<String> soap(String path,
                                             String namespace,
                                             String body,
                                             String username,
                                             String password) {
        var credentials = Base64.getEncoder()
                .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));

        return send(soapRequest(path, namespace, body)
                .header("Authorization", "Basic " + credentials)
                .build());
    }

    private static HttpRequest.Builder soapRequest(String path, String namespace, String body) {
        var envelope = """
                <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/" xmlns:n="%s">
                  <soap:Body>%s</soap:Body>
                </soap:Envelope>""".formatted(namespace, body);

        return HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .header("Content-Type", "text/xml; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(envelope));
    }

    private static HttpResponse<String> send(HttpRequest request) {
        try {
            return HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
