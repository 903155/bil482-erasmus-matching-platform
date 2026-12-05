package com.sangreyoro.matching.presentation;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/**
 * Embedded HTTP server of the JDK (no external web framework). A fixed thread pool serves the requests.
 * Each use case registers its own API controller under a context path (e.g. /api/register for UC1); the JDK
 * server sends every request to the context with the longest matching path, so /api/register/... goes to the
 * UC1 controller and the rest of /api/ to the UC2 controller.
 */
public class WebServer {
    private static final Logger LOG = Logger.getLogger(WebServer.class.getName());
    private final HttpServer server;
    private final ExecutorService pool;

    /** UC2 only (kept for the PA2 tests). */
    public WebServer(int port, MatchController api) throws IOException {
        this(port, Map.of("/api/", api));
    }

    /** @param apis context path → controller, e.g. "/api/" → UC2, "/api/register" → UC1 */
    public WebServer(int port, Map<String, HttpHandler> apis) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        pool = Executors.newFixedThreadPool(Math.max(4, Runtime.getRuntime().availableProcessors() * 2));
        server.setExecutor(pool);
        new LinkedHashMap<>(apis).forEach(server::createContext);
        server.createContext("/", new StaticFileHandler());
    }

    public void start() {
        server.start();
        LOG.info(() -> "Erasmus & Local Student Matching Platform running on http://localhost:" + port());
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        pool.shutdownNow();
    }
}
