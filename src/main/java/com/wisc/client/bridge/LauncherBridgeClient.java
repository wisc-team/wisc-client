package com.wisc.client.bridge;

import com.wisc.client.util.MiniJson;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lightweight localhost HTTP client that talks to Wisc Launcher's ClientBridgeServer.
 * Fails silently when the launcher is closed or unreachable.
 */
public final class LauncherBridgeClient {
    private static final int TIMEOUT_MS = 1500;
    private static final System.Logger LOGGER = System.getLogger(LauncherBridgeClient.class.getName());

    private final int port;
    private final Path tokenFile;
    private final ConnectionOpener connectionOpener;

    public LauncherBridgeClient(int port, Path tokenFile) {
        this(port, tokenFile, url -> (HttpURLConnection) url.openConnection());
    }

    LauncherBridgeClient(int port, Path tokenFile, ConnectionOpener connectionOpener) {
        this.port = port;
        this.tokenFile = tokenFile;
        this.connectionOpener = connectionOpener;
    }

    @FunctionalInterface
    interface ConnectionOpener {
        HttpURLConnection open(URL url) throws Exception;
    }

    public boolean isConfigured() {
        return port > 0 && tokenFile != null && Files.isRegularFile(tokenFile);
    }

    public void notifyReadyAsync(String clientVersion) {
        if (!isConfigured()) {
            return;
        }
        Thread worker = new Thread(() -> {
            try {
                if (checkHealth()) {
                    Map<String, Object> event = new LinkedHashMap<>();
                    event.put("type", "ready");
                    event.put("clientVersion", clientVersion == null ? "0.1.0" : clientVersion);
                    postEvent(event);
                }
            } catch (Exception ex) {
                logFailure("ready notification", ex);
            }
        }, "wisc-bridge-handshake");
        worker.setDaemon(true);
        worker.start();
    }

    public boolean checkHealth() {
        try {
            String body = request("GET", "/health", null);
            if (body == null) {
                return false;
            }
            Map<String, Object> parsed = MiniJson.parseObject(body);
            return Boolean.TRUE.equals(parsed.get("ok"));
        } catch (Exception ex) {
            logFailure("health check", ex);
            return false;
        }
    }

    public Map<String, Object> fetchSession() {
        try {
            String body = request("GET", "/session", null);
            return body == null ? Map.of() : MiniJson.parseObject(body);
        } catch (Exception ex) {
            logFailure("session request", ex);
            return Map.of();
        }
    }

    public boolean postEvent(Map<String, Object> event) {
        try {
            String body = request("POST", "/events", MiniJson.stringify(event));
            if (body == null) {
                return false;
            }
            Map<String, Object> parsed = MiniJson.parseObject(body);
            return Boolean.TRUE.equals(parsed.get("ok"));
        } catch (Exception ex) {
            logFailure("event request", ex);
            return false;
        }
    }

    private String readToken() {
        if (tokenFile == null || !Files.isRegularFile(tokenFile)) {
            return "";
        }
        try {
            return Files.readString(tokenFile, StandardCharsets.UTF_8).trim();
        } catch (Exception ex) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Unable to read the launcher bridge token file ({0}).",
                    ex.getClass().getSimpleName());
            return "";
        }
    }

    private static void logFailure(String operation, Exception exception) {
        // Do not log exception messages: they may contain request details or local paths.
        LOGGER.log(System.Logger.Level.DEBUG,
                "Launcher bridge {0} failed ({1}).",
                operation,
                exception.getClass().getSimpleName());
    }

    private String request(String method, String path, String jsonBody) throws Exception {
        String token = readToken();
        if (port <= 0 || token.isEmpty()) {
            return null;
        }
        URL url = URI.create("http://127.0.0.1:" + port + path).toURL();
        HttpURLConnection conn = connectionOpener.open(url);
        conn.setRequestMethod(method);
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        if (jsonBody != null) {
            byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = conn.getOutputStream()) {
                out.write(bytes);
            }
        }
        int status = conn.getResponseCode();
        try {
            boolean successful = status >= 200 && status < 300;
            InputStream stream = successful ? conn.getInputStream() : conn.getErrorStream();
            if (stream == null) {
                if (!successful) {
                    LOGGER.log(System.Logger.Level.DEBUG,
                            "Launcher bridge request {0} returned HTTP {1}.", path, status);
                }
                return null;
            }
            try (stream) {
                String body = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                if (!successful) {
                    LOGGER.log(System.Logger.Level.DEBUG,
                            "Launcher bridge request {0} returned HTTP {1}.", path, status);
                    return null;
                }
                return body;
            }
        } finally {
            conn.disconnect();
        }
    }
}
