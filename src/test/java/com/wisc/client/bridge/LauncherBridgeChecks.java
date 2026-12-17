package com.wisc.client.bridge;

import com.wisc.client.util.MiniJson;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Dependency-free launcher bridge checks that do not open a loopback socket. */
public final class LauncherBridgeChecks {
    private static final String TOKEN = "synthetic-test-token";

    private LauncherBridgeChecks() {
    }

    public static int run() throws Exception {
        Path directory = Files.createTempDirectory("wisc-client-bridge-check-");
        try {
            Path tokenPath = directory.resolve("token.txt");
            Files.writeString(tokenPath, TOKEN, StandardCharsets.UTF_8);

            AtomicInteger unauthorizedRequests = new AtomicInteger();
            AtomicReference<Map<String, Object>> lastEvent = new AtomicReference<>();
            CountDownLatch readyEvent = new CountDownLatch(1);
            LauncherBridgeClient.ConnectionOpener opener = url -> new FakeConnection(
                    url, TOKEN, unauthorizedRequests, lastEvent, readyEvent);
            LauncherBridgeClient client = new LauncherBridgeClient(
                    45678, tokenPath, opener);

            int checks = 0;
            checks += check(client.isConfigured(), "bridge detects a configured token file");
            checks += check(client.checkHealth(), "bridge health request authenticates");
            checks += check("TestPlayer".equals(client.fetchSession().get("username")),
                    "bridge fetches session data");
            checks += check(client.postEvent(Map.of("type", "test", "value", 42)),
                    "bridge posts events");

            client.notifyReadyAsync("test-version");
            checks += check(readyEvent.await(3, TimeUnit.SECONDS), "bridge sends asynchronous ready event");
            checks += check("ready".equals(lastEvent.get().get("type")),
                    "ready event has the expected type");
            checks += check("test-version".equals(lastEvent.get().get("clientVersion")),
                    "ready event carries client version");

            Path invalidTokenPath = directory.resolve("invalid-token.txt");
            Files.writeString(invalidTokenPath, "wrong-synthetic-token", StandardCharsets.UTF_8);
            LauncherBridgeClient invalidClient = new LauncherBridgeClient(
                    45678, invalidTokenPath, opener);
            checks += check(!invalidClient.checkHealth(), "bridge rejects an invalid token");
            checks += check(unauthorizedRequests.get() == 1,
                    "invalid token is rejected exactly once");
            return checks;
        } finally {
            deleteTree(directory);
        }
    }

    private static int check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
        return 1;
    }

    private static void deleteTree(Path directory) throws IOException {
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted((left, right) -> right.compareTo(left)).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static final class FakeConnection extends HttpURLConnection {
        private final String expectedToken;
        private final AtomicInteger unauthorizedRequests;
        private final AtomicReference<Map<String, Object>> lastEvent;
        private final CountDownLatch readyEvent;
        private final ByteArrayOutputStream requestBody = new ByteArrayOutputStream();
        private byte[] responseBody = new byte[0];
        private int status;
        private boolean prepared;

        FakeConnection(
                URL url,
                String expectedToken,
                AtomicInteger unauthorizedRequests,
                AtomicReference<Map<String, Object>> lastEvent,
                CountDownLatch readyEvent) {
            super(url);
            this.expectedToken = expectedToken;
            this.unauthorizedRequests = unauthorizedRequests;
            this.lastEvent = lastEvent;
            this.readyEvent = readyEvent;
        }

        @Override
        public void connect() {
            connected = true;
        }

        @Override
        public void disconnect() {
            connected = false;
        }

        @Override
        public boolean usingProxy() {
            return false;
        }

        @Override
        public OutputStream getOutputStream() {
            return requestBody;
        }

        @Override
        public int getResponseCode() throws IOException {
            prepareResponse();
            return status;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            prepareResponse();
            if (status < 200 || status >= 300) {
                throw new IOException("Synthetic HTTP error");
            }
            return new ByteArrayInputStream(responseBody);
        }

        @Override
        public InputStream getErrorStream() {
            try {
                prepareResponse();
            } catch (IOException exception) {
                return null;
            }
            return status >= 200 && status < 300 ? null : new ByteArrayInputStream(responseBody);
        }

        private void prepareResponse() throws IOException {
            if (prepared) {
                return;
            }
            prepared = true;
            if (!("Bearer " + expectedToken).equals(getRequestProperty("Authorization"))) {
                unauthorizedRequests.incrementAndGet();
                setResponse(401, "{\"ok\":false}");
                return;
            }

            switch (url.getPath()) {
                case "/health" -> setResponse(200, "{\"ok\":true}");
                case "/session" -> setResponse(200, "{\"username\":\"TestPlayer\"}");
                case "/events" -> {
                    Map<String, Object> event = MiniJson.parseObject(
                            requestBody.toString(StandardCharsets.UTF_8));
                    lastEvent.set(event);
                    if ("ready".equals(event.get("type"))) {
                        readyEvent.countDown();
                    }
                    setResponse(200, "{\"ok\":true}");
                }
                default -> setResponse(404, "{\"ok\":false}");
            }
        }

        private void setResponse(int responseStatus, String body) {
            status = responseStatus;
            responseBody = body.getBytes(StandardCharsets.UTF_8);
        }
    }
}
