package com.macao.gatewayservice.support;

import com.macao.gatewayservice.filters.UserHeadersFilter;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public final class StubBackend {

    private static HttpServer server;

    private StubBackend() {
    }

    public static synchronized String url() {
        if (server == null) {
            server = start();
        }
        return "http://localhost:" + server.getAddress().getPort();
    }

    private static HttpServer start() {
        try {
            HttpServer httpServer = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            httpServer.createContext("/.well-known/jwks.json",
                    exchange -> respond(exchange, "application/json", TestTokens.publicJwks()));
            httpServer.createContext("/", exchange -> respond(exchange, "text/plain",
                    header(exchange, UserHeadersFilter.USER_ID) + "|" + header(exchange, UserHeadersFilter.USERNAME)));
            httpServer.start();
            return httpServer;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String header(HttpExchange exchange, String name) {
        String value = exchange.getRequestHeaders().getFirst(name);
        return value != null ? value : "-";
    }

    private static void respond(HttpExchange exchange, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
