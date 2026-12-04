package dev.rafex.insightbloom.users.adapters.outbound.ticketsigner;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** El firmador (uvicorn) no acepta upgrade h2c: la petición debe ir en HTTP/1.1 con su cuerpo. */
class HttpPlatformTicketSignerTest {
    private HttpServer server;

    @AfterEach
    void stop() { if (server != null) server.stop(0); }

    @Test
    void sendsTheBodyOverHttp11WithoutUpgrade() throws Exception {
        final AtomicReference<String> body = new AtomicReference<>();
        final AtomicReference<String> upgrade = new AtomicReference<>();
        final AtomicReference<String> auth = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/internal/v1/tickets/sign", exchange -> {
            upgrade.set(exchange.getRequestHeaders().getFirst("Upgrade"));
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            final byte[] out = "{\"keyId\":\"k1\",\"publicKeySpki\":\"spki\",\"signature\":\"sig\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();

        final var signer = new HttpPlatformTicketSigner(
                "http://localhost:" + server.getAddress().getPort() + "/", "secret-token");
        final var signed = signer.sign("event-1", "{\"ticket\":\"t1\"}");

        assertNull(upgrade.get(), "no debe pedir upgrade h2c");
        assertEquals("Bearer secret-token", auth.get());
        assertTrue(body.get().contains("\"eventUuid\":\"event-1\""), body.get());
        assertTrue(body.get().contains("\"payload\":"), body.get());
        assertEquals("k1", signed.keyId());
        assertEquals("sig", signed.signatureBase64Url());
    }

    @Test
    void nonOkResponseIsSignerUnavailable() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/internal/v1/tickets/sign", exchange -> {
            exchange.sendResponseHeaders(422, -1);
            exchange.close();
        });
        server.start();

        final var signer = new HttpPlatformTicketSigner("http://localhost:" + server.getAddress().getPort(), "t");
        final var error = assertThrows(IllegalStateException.class, () -> signer.sign("e", "{}"));
        assertEquals("ticket_signer_unavailable", error.getMessage());
    }
}
