package com.taobao.arthas.mcp.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taobao.arthas.mcp.server.protocol.spec.HttpHeaders;
import com.taobao.arthas.mcp.server.protocol.spec.McpSchema;
import com.taobao.arthas.mcp.server.util.JsonParser;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class ArthasMcpToolsIT {

    private static final ObjectMapper OBJECT_MAPPER = JsonParser.getObjectMapper();

    @Test
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    void should_list_tools_and_call_tool_via_mcp() throws Exception {
        Assumptions.assumeFalse(isWindows(), "集成测试依赖 bash/as.sh，Windows 环境跳过");

        Path arthasHome = resolveArthasBinDir();
        assertThat(arthasHome).isDirectory();
        assertThat(arthasHome.resolve("as.sh")).exists();
        assertThat(arthasHome.resolve("arthas-core.jar")).exists();
        assertThat(arthasHome.resolve("arthas-agent.jar")).exists();

        int telnetPort = 0;
        int httpPort = findFreePort();

        Process targetJvm = null;
        Path tempHome = null;
        try {
            tempHome = Files.createTempDirectory("arthas-mcp-it-home");

            Path targetLog = tempHome.resolve("target-jvm.log");
            targetJvm = startTargetJvm(targetLog);
            long targetPid = ProcessPid.pidOf(targetJvm);

            Path attachLog = tempHome.resolve("attach.log");
            runAttach(arthasHome, tempHome, attachLog, targetPid, telnetPort, httpPort);

            waitForPortOpen("127.0.0.1", httpPort, Duration.ofSeconds(30));

            StreamableMcpHttpClient client = new StreamableMcpHttpClient("127.0.0.1", httpPort, "/mcp");
            String sessionId = retry(Duration.ofSeconds(30), client::initialize);
            client.sendInitializedNotification(sessionId);
            client.assertSseAdvertisesCloseWithoutConnectionHeader(sessionId);

            McpSchema.ListToolsResult toolsResult = client.listTools(sessionId);
            assertThat(toolsResult.getTools()).isNotNull();
            assertThat(toolsResult.getTools().size()).isGreaterThanOrEqualTo(10);

            Set<String> toolNames = new HashSet<>();
            for (McpSchema.Tool tool : toolsResult.getTools()) {
                toolNames.add(tool.getName());
            }
            assertThat(toolNames).contains("jvm", "jad", "thread", "version");
            assertThat(toolNames).contains("watch", "tt", "line");

            McpSchema.Tool watchTool = toolsResult.getTools().stream()
                    .filter(t -> "watch".equals(t.getName()))
                    .findFirst()
                    .orElse(null);
            assertThat(watchTool).as("watch tool should exist in listTools").isNotNull();
            assertThat(watchTool.getInputSchema()).isNotNull();
            assertThat(watchTool.getInputSchema().getProperties()).containsKey("sizeLimit");
            if (watchTool.getInputSchema().getRequired() != null) {
                assertThat(watchTool.getInputSchema().getRequired()).doesNotContain("sizeLimit");
            }

            McpSchema.Tool ttTool = toolsResult.getTools().stream()
                    .filter(t -> "tt".equals(t.getName()))
                    .findFirst()
                    .orElse(null);
            assertThat(ttTool).as("tt tool should exist in listTools").isNotNull();
            assertThat(ttTool.getInputSchema()).isNotNull();
            assertThat(ttTool.getInputSchema().getProperties()).containsKey("sizeLimit");
            if (ttTool.getInputSchema().getRequired() != null) {
                assertThat(ttTool.getInputSchema().getRequired()).doesNotContain("sizeLimit");
            }

            McpSchema.Tool lineTool = toolsResult.getTools().stream()
                    .filter(t -> "line".equals(t.getName()))
                    .findFirst()
                    .orElse(null);
            assertThat(lineTool).as("line tool should exist in listTools").isNotNull();
            assertThat(lineTool.getInputSchema()).isNotNull();
            assertThat(lineTool.getInputSchema().getProperties()).containsKey("classPattern");
            assertThat(lineTool.getInputSchema().getProperties()).containsKey("line");
            assertThat(lineTool.getInputSchema().getProperties()).containsKey("listLines");

            // list-lines 只读取 LineNumberTable，不增强目标类
            Map<String, Object> listLinesArgs = new HashMap<>();
            listLinesArgs.put("classPattern", "com.taobao.arthas.mcp.it.TargetJvmApp");
            listLinesArgs.put("methodPattern", "hotMethod");
            listLinesArgs.put("listLines", true);
            McpSchema.CallToolResult listLinesResult = client.callTool(sessionId, "line", listLinesArgs);
            assertThat(listLinesResult).isNotNull();
            assertThat(listLinesResult.getIsError()).isNotEqualTo(Boolean.TRUE);
            JsonNode listLinesBody = OBJECT_MAPPER.readTree(extractTextContent(listLinesResult));
            JsonNode lineListNode = findResultByType(listLinesBody.path("results"), "line-list");
            assertThat(lineListNode).as("line --list-lines should return line-list results").isNotNull();
            assertThat(lineListNode.path("lines").isArray()).isTrue();
            assertThat(lineListNode.path("lines").size()).isGreaterThan(0);

            McpSchema.CallToolResult callToolResult = client.callTool(sessionId, "jvm", Collections.emptyMap());
            assertThat(callToolResult).isNotNull();
            assertThat(callToolResult.getIsError()).isNotEqualTo(Boolean.TRUE);
            assertThat(callToolResult.getContent()).isNotNull().isNotEmpty();

            McpSchema.CallToolResult versionResult = client.callTool(sessionId, "version", Collections.emptyMap());
            assertThat(versionResult).isNotNull();
            assertThat(versionResult.getIsError()).isNotEqualTo(Boolean.TRUE);
            String versionText = extractTextContent(versionResult);
            JsonNode versionBody = OBJECT_MAPPER.readTree(versionText);
            assertThat(versionBody.path("success").asBoolean()).isTrue();
            JsonNode versionNode = findResultByType(versionBody.path("results"), "version");
            assertThat(versionNode).isNotNull();
            assertThat(versionNode.path("version").asText()).isNotBlank();
        } finally {
            if (targetJvm != null) {
                targetJvm.destroy();
                if (!targetJvm.waitFor(5, TimeUnit.SECONDS)) {
                    targetJvm.destroyForcibly();
                }
            }
            if (tempHome != null) {
                deleteDirectoryQuietly(tempHome);
            }
        }
    }

    private static String extractTextContent(McpSchema.CallToolResult result) {
        for (McpSchema.Content content : result.getContent()) {
            if (content instanceof McpSchema.TextContent) {
                String text = ((McpSchema.TextContent) content).getText();
                if (text != null && !text.trim().isEmpty()) {
                    return text;
                }
            }
        }
        throw new IllegalStateException("tool 返回内容中没有文本结果: " + result.getContent());
    }

    private static JsonNode findResultByType(JsonNode results, String type) {
        if (results == null || !results.isArray()) {
            return null;
        }
        for (JsonNode result : results) {
            if (type.equals(result.path("type").asText())) {
                return result;
            }
        }
        return null;
    }

    private static String retry(Duration timeout, IoSupplier<String> supplier) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        Exception last = null;
        while (System.nanoTime() < deadline) {
            try {
                return supplier.get();
            } catch (Exception e) {
                last = e;
                Thread.sleep(200);
            }
        }
        if (last != null) {
            throw last;
        }
        throw new IllegalStateException("重试超时");
    }

    @FunctionalInterface
    private interface IoSupplier<T> {
        T get() throws Exception;
    }

    private static void runAttach(Path arthasHome, Path tempHome, Path attachLog, long targetPid,
                                  int telnetPort, int httpPort) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("bash");
        command.add(arthasHome.resolve("as.sh").toString());
        command.add("--attach-only");
        command.add("--arthas-home");
        command.add(arthasHome.toString());
        command.add("--target-ip");
        command.add("127.0.0.1");
        command.add("--telnet-port");
        command.add(String.valueOf(telnetPort));
        command.add("--http-port");
        command.add(String.valueOf(httpPort));
        command.add(String.valueOf(targetPid));

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        pb.redirectOutput(attachLog.toFile());
        Map<String, String> env = pb.environment();
        env.put("JAVA_HOME", System.getProperty("java.home"));
        env.put("HOME", tempHome.toAbsolutePath().toString());

        Process attach = pb.start();
        if (!attach.waitFor(90, TimeUnit.SECONDS)) {
            attach.destroyForcibly();
            Assertions.fail("as.sh attach 超时: " + attachLog);
        }
        if (attach.exitValue() != 0) {
            Assertions.fail("as.sh attach 失败(exit=" + attach.exitValue() + "): " + attachLog);
        }
    }

    private static Process startTargetJvm(Path targetLog) throws IOException {
        String javaBin = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = Paths.get(System.getProperty("basedir"), "target", "test-classes").toString();
        ProcessBuilder pb = new ProcessBuilder(javaBin, "-cp", classpath, TargetJvmApp.class.getName());
        pb.redirectErrorStream(true);
        pb.redirectOutput(targetLog.toFile());
        return pb.start();
    }

    private static Path resolveArthasBinDir() {
        String basedir = System.getProperty("basedir");
        assertThat(basedir).as("Maven surefire/failsafe should set system property 'basedir'").isNotBlank();
        return Paths.get(basedir).resolve("../packaging/target/arthas-bin").normalize();
    }

    private static int findFreePort() throws IOException {
        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        }
    }

    private static void waitForPortOpen(String host, int port, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 500);
                return;
            } catch (IOException ignored) {
                Thread.sleep(200);
            }
        }
        throw new IllegalStateException("等待端口监听超时: " + host + ":" + port);
    }

    private static boolean isWindows() {
        String os = System.getProperty("os.name");
        return os != null && os.toLowerCase(Locale.ROOT).contains("win");
    }

    private static void deleteDirectoryQuietly(Path dir) {
        try {
            if (!Files.exists(dir)) {
                return;
            }
            Files.walk(dir)
                    .sorted(Comparator.reverseOrder())
                    .map(Path::toFile)
                    .forEach(File::delete);
        } catch (Exception ignored) {
        }
    }

    private static final class ProcessPid {
        private ProcessPid() {
        }

        static long pidOf(Process process) {
            // Java 9+
            try {
                return (Long) Process.class.getMethod("pid").invoke(process);
            } catch (Exception ignored) {
                // Java 8 fallback
            }
            try {
                java.lang.reflect.Field pidField = process.getClass().getDeclaredField("pid");
                pidField.setAccessible(true);
                Object value = pidField.get(process);
                if (value instanceof Number) {
                    return ((Number) value).longValue();
                }
                throw new IllegalStateException("Unsupported pid field type: " + value);
            } catch (Exception e) {
                throw new IllegalStateException("无法获取目标 JVM pid", e);
            }
        }
    }

    private static final class StreamableMcpHttpClient {
        private final String baseUrl;
        private final String mcpEndpoint;

        StreamableMcpHttpClient(String host, int port, String mcpEndpoint) {
            this.baseUrl = "http://" + host + ":" + port;
            this.mcpEndpoint = mcpEndpoint;
        }

        String initialize() throws Exception {
            McpSchema.InitializeRequest init = new McpSchema.InitializeRequest(
                    McpSchema.LATEST_PROTOCOL_VERSION,
                    new McpSchema.ClientCapabilities(null, null, null, null),
                    new McpSchema.Implementation("arthas-mcp-it", "1.0.0")
            );
            McpSchema.JSONRPCRequest request = new McpSchema.JSONRPCRequest(
                    McpSchema.JSONRPC_VERSION,
                    McpSchema.METHOD_INITIALIZE,
                    1,
                    init
            );

            HttpURLConnection conn = openPostConnection(null);
            try {
                writeJson(conn, request);

                int code = conn.getResponseCode();
                String body = readBody(conn);
                if (code != 200) {
                    throw new IllegalStateException("initialize 失败: http=" + code + ", body=" + body);
                }

                String sessionId = conn.getHeaderField(HttpHeaders.MCP_SESSION_ID);
                if (sessionId == null || sessionId.trim().isEmpty()) {
                    throw new IllegalStateException("initialize 未返回 mcp-session-id header, body=" + body);
                }

                McpSchema.JSONRPCMessage msg = McpSchema.deserializeJsonRpcMessage(OBJECT_MAPPER, body);
                if (!(msg instanceof McpSchema.JSONRPCResponse)) {
                    throw new IllegalStateException("initialize 响应不是 JSONRPCResponse: " + body);
                }
                McpSchema.JSONRPCResponse resp = (McpSchema.JSONRPCResponse) msg;
                if (resp.getError() != null) {
                    throw new IllegalStateException("initialize 返回 error: " + OBJECT_MAPPER.writeValueAsString(resp.getError()));
                }
                return sessionId;
            } finally {
                conn.disconnect();
            }
        }

        void sendInitializedNotification(String sessionId) throws Exception {
            int maxAttempts = 5;
            IOException last = null;
            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                try {
                    doSendInitializedNotification(sessionId);
                    return;
                } catch (IOException e) {
                    last = e;
                    if (attempt < maxAttempts) {
                        Thread.sleep(200L * attempt);
                    }
                }
            }
            throw new IllegalStateException("notifications/initialized 重试 " + maxAttempts + " 次后仍然失败", last);
        }

        private void doSendInitializedNotification(String sessionId) throws Exception {
            McpSchema.JSONRPCNotification notification = new McpSchema.JSONRPCNotification(
                    McpSchema.JSONRPC_VERSION,
                    McpSchema.METHOD_NOTIFICATION_INITIALIZED,
                    Collections.emptyMap()
            );
            HttpURLConnection conn = openPostConnection(sessionId);
            try {
                writeJson(conn, notification);
                int code = conn.getResponseCode();
                if (code != 202 && code != 200) {
                    throw new IllegalStateException("notifications/initialized 失败: http=" + code + ", body=" + readBody(conn));
                }
            } finally {
                conn.disconnect();
            }
        }

        void assertSseAdvertisesCloseWithoutConnectionHeader(String sessionId) throws Exception {
            McpSchema.JSONRPCRequest ping = new McpSchema.JSONRPCRequest(
                    McpSchema.JSONRPC_VERSION, McpSchema.METHOD_PING, 4, Collections.emptyMap());
            // HTTP/1.1 请求省略 Connection 头时，客户端默认可以复用连接。
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + mcpEndpoint))
                    .version(HttpClient.Version.HTTP_1_1)
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream, application/json")
                    .header(HttpHeaders.MCP_SESSION_ID, sessionId)
                    .header(HttpHeaders.PROTOCOL_VERSION, McpSchema.LATEST_PROTOCOL_VERSION)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(OBJECT_MAPPER.writeValueAsBytes(ping)))
                    .build();
            HttpResponse<Void> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("text/event-stream");
            assertThat(response.headers().firstValue("Connection").orElse(null)).isEqualToIgnoringCase("close");
        }

        McpSchema.ListToolsResult listTools(String sessionId) throws Exception {
            McpSchema.PaginatedRequest params = new McpSchema.PaginatedRequest(null);
            McpSchema.JSONRPCRequest request = new McpSchema.JSONRPCRequest(
                    McpSchema.JSONRPC_VERSION,
                    McpSchema.METHOD_TOOLS_LIST,
                    2,
                    params
            );
            McpSchema.JSONRPCResponse response = postRequestExpectSseResponse(sessionId, request, Duration.ofSeconds(30));
            if (response.getError() != null) {
                throw new IllegalStateException("tools/list 返回 error: " + OBJECT_MAPPER.writeValueAsString(response.getError()));
            }
            return OBJECT_MAPPER.convertValue(response.getResult(), McpSchema.ListToolsResult.class);
        }

        McpSchema.CallToolResult callTool(String sessionId, String toolName, Map<String, Object> arguments) throws Exception {
            McpSchema.CallToolRequest params = new McpSchema.CallToolRequest(toolName, arguments, null);
            McpSchema.JSONRPCRequest request = new McpSchema.JSONRPCRequest(
                    McpSchema.JSONRPC_VERSION,
                    McpSchema.METHOD_TOOLS_CALL,
                    3,
                    params
            );
            McpSchema.JSONRPCResponse response = postRequestExpectSseResponse(sessionId, request, Duration.ofSeconds(60));
            if (response.getError() != null) {
                throw new IllegalStateException("tools/call 返回 error: " + OBJECT_MAPPER.writeValueAsString(response.getError()));
            }
            return OBJECT_MAPPER.convertValue(response.getResult(), McpSchema.CallToolResult.class);
        }

        private HttpURLConnection openPostConnection(String sessionId) throws IOException {
            URL url = new URL(baseUrl + mcpEndpoint);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(5_000);
            conn.setReadTimeout(30_000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream, application/json");
            conn.setRequestProperty("Connection", "close");
            if (sessionId != null) {
                conn.setRequestProperty(HttpHeaders.MCP_SESSION_ID, sessionId);
            }
            return conn;
        }

        private static void writeJson(HttpURLConnection conn, Object body) throws IOException {
            byte[] bytes = OBJECT_MAPPER.writeValueAsBytes(body);
            conn.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }
        }

        private static String readBody(HttpURLConnection conn) throws IOException {
            InputStream is = null;
            try {
                is = conn.getInputStream();
            } catch (IOException e) {
                is = conn.getErrorStream();
            }
            if (is == null) {
                return "";
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                return sb.toString();
            }
        }

        private McpSchema.JSONRPCResponse postRequestExpectSseResponse(String sessionId, McpSchema.JSONRPCRequest request, Duration timeout)
                throws Exception {
            HttpURLConnection conn = openPostConnection(sessionId);
            try {
                conn.setReadTimeout((int) timeout.toMillis());
                writeJson(conn, request);

                int code = conn.getResponseCode();
                if (code != 200) {
                    throw new IllegalStateException(request.getMethod() + " 失败: http=" + code + ", body=" + readBody(conn));
                }

                // 服务端发送完整的 SSE 响应后会关闭连接，不能让客户端缓存并复用该连接。
                assertThat(conn.getHeaderField("Connection")).isEqualToIgnoringCase("close");

                try (InputStream is = conn.getInputStream()) {
                    return readJsonRpcResponseFromSse(is, request.getId());
                }
            } finally {
                conn.disconnect();
            }
        }

        private static McpSchema.JSONRPCResponse readJsonRpcResponseFromSse(InputStream inputStream, Object expectedId) throws Exception {
            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            String line;
            String data = null;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("data:")) {
                    data = line.substring("data:".length()).trim();
                    continue;
                }
                if (line.isEmpty() && data != null) {
                    McpSchema.JSONRPCMessage msg = McpSchema.deserializeJsonRpcMessage(OBJECT_MAPPER, data);
                    data = null;
                    if (msg instanceof McpSchema.JSONRPCResponse) {
                        McpSchema.JSONRPCResponse resp = (McpSchema.JSONRPCResponse) msg;
                        if (Objects.equals(resp.getId(), expectedId)) {
                            return resp;
                        }
                    }
                }
            }
            throw new IllegalStateException("未从 SSE 流中读取到期望的 JSONRPCResponse, id=" + expectedId);
        }
    }
}
