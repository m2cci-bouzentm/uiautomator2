package com.github.uiautomator2.stub;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.googlecode.jsonrpc4j.JsonRpcServer;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import fi.iki.elonen.NanoHTTPD;

import static org.junit.Assert.assertTrue;

/**
 * A server started with a token rejects requests without it, serves them with it, and runs /shell commands.
 */
public class AuthenticatedServerTest {
    private static final String TOKEN = "0123456789abcdef0123456789abcdef-test";
    private static final String ECHO = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"echo\",\"params\":[\"hello\"]}";

    private AutomatorHttpServer server;

    @Before
    public void setUp() throws IOException {
        JsonRpcServer rpc = new JsonRpcServer(new ObjectMapper(), new AutomatorHttpServerTest.EchoServiceImpl(), AutomatorHttpServerTest.EchoService.class);
        server = new AutomatorHttpServer("127.0.0.1", 0, new AccessGuard(TOKEN));
        server.route("/jsonrpc/0", rpc);
        server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false);
    }

    @After
    public void tearDown() {
        server.stop();
    }

    @Test
    public void rejectsRequestsWithoutToken() throws IOException {
        assertTrue(post("/jsonrpc/0", ECHO, null).startsWith("HTTP/1.1 401"));
        assertTrue(post("/ping", "", null).startsWith("HTTP/1.1 401"));
        assertTrue(post("/shell", "{\"command\":\"id\"}", null).startsWith("HTTP/1.1 401"));
    }

    @Test
    public void rejectsWrongToken() throws IOException {
        assertTrue(post("/jsonrpc/0", ECHO, "Bearer wrong-token-wrong-token-wrong-token").startsWith("HTTP/1.1 401"));
    }

    @Test
    public void servesJsonRpcWithToken() throws IOException {
        String response = post("/jsonrpc/0", ECHO, "Bearer " + TOKEN);
        assertTrue(response, response.startsWith("HTTP/1.1 200") && response.contains("\"result\":\"hello\""));
    }

    @Test
    public void runsShellCommandWithToken() throws IOException {
        String response = post("/shell", "{\"command\":\"echo shell-ok\",\"timeoutSeconds\":5}", "Bearer " + TOKEN);
        assertTrue(response, response.startsWith("HTTP/1.1 200") && response.contains("shell-ok") && response.contains("\"exitCode\":0"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void refusesShortTokens() {
        new AccessGuard("too-short");
    }

    private String post(String path, String body, String authorization) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        try (Socket socket = new Socket("127.0.0.1", server.getListeningPort())) {
            socket.setSoTimeout(10000);
            OutputStream out = socket.getOutputStream();
            String headers = "POST " + path + " HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Type: application/json\r\n"
                    + (authorization == null ? "" : "Authorization: " + authorization + "\r\n")
                    + "Content-Length: " + data.length + "\r\nConnection: close\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.UTF_8));
            out.write(data);
            out.flush();
            InputStream in = socket.getInputStream();
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                response.write(buffer, 0, read);
            }
            return new String(response.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
