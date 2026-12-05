package dev.rafex.insightbloom.users.adapters.outbound.ticketsigner;

import dev.rafex.insightbloom.users.application.usecases.PlatformTicketSigner;
import dev.rafex.ether.json.JsonUtils;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Authenticated users-to-signer client. The private key is never part of this protocol. */
public final class HttpPlatformTicketSigner implements PlatformTicketSigner {
    private static final Logger LOG = Logger.getLogger(HttpPlatformTicketSigner.class.getName());
    private final URI endpoint;
    private final String token;
    // HTTP/1.1 explícito: con el valor por defecto (HTTP/2) el cliente pide un upgrade h2c sobre
    // http://, uvicorn lo rechaza y el cuerpo del POST se pierde (422 body:missing en el firmador).
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2)).build();

    public HttpPlatformTicketSigner(final String baseUrl, final String token) {
        this.endpoint = URI.create(baseUrl.replaceAll("/$", "") + "/internal/v1/tickets/sign");
        this.token = token;
    }

    @Override public Signed sign(final String conferenceUuid, final String canonicalPayload) {
        if (token == null || token.isBlank()) throw new IllegalStateException("ticket_signer_not_configured");
        try {
            final String payload = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(canonicalPayload.getBytes(StandardCharsets.UTF_8));
            final String body = JsonUtils.toJson(Map.of("eventUuid", conferenceUuid, "payload", payload));
            final HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(5))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            final HttpResponse<String> response = send(request);
            if (response.statusCode() != 200) {
                LOG.warning("ticket signer responded HTTP " + response.statusCode());
                throw new IllegalStateException("ticket_signer_unavailable");
            }
            final var json = JsonUtils.codec().readTree(response.body());
            return new Signed(json.path("keyId").asText(), json.path("publicKeySpki").asText(),
                    json.path("signature").asText());
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("ticket_signer_unavailable", e);
        } catch (final Exception e) {
            if (e instanceof IllegalStateException state) throw state;
            LOG.log(Level.WARNING, "ticket signer call failed", e);
            throw new IllegalStateException("ticket_signer_unavailable", e);
        }
    }

    /** Una conexión keep-alive ya cerrada falla en la primera llamada tras un rato inactivo: se reintenta una vez. */
    private HttpResponse<String> send(final HttpRequest request) throws java.io.IOException, InterruptedException {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (final java.io.IOException first) {
            LOG.log(Level.WARNING, "ticket signer call failed, retrying once", first);
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
