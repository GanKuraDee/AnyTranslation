package com.anytranslation.translation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class TranslatorClient {
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final int MAX_GET_QUERY_LENGTH = 1600;
    private static final int CONNECT_TIMEOUT_MS = 6_000;
    private static final String GTX_ENDPOINT =
            "https://translate.googleapis.com/translate_a/single?client=gtx&dt=t";
    private static final String CHROME_EX_ENDPOINT =
            "https://clients5.google.com/translate_a/t?client=dict-chrome-ex";

    public TranslatorClient() {
    }

    public String translate(
            String text,
            String sourceLang,
            String targetLang,
            int timeoutSeconds
    ) throws IOException, InterruptedException {
        if (text == null || text.isEmpty()) return "";
        String src = (sourceLang == null || sourceLang.trim().isEmpty()) ? "auto" : sourceLang.trim();
        String tgt = (targetLang == null || targetLang.trim().isEmpty()) ? "ja" : targetLang.trim();
        int readTimeoutMs = Math.max(2, Math.min(30, timeoutSeconds)) * 1000;

        IOException firstError;
        try {
            return callGtx(text, src, tgt, readTimeoutMs);
        } catch (IOException e) {
            firstError = e;
            if (!isRetryableStatus(e)) {
                throw e;
            }
        }

        try {
            return callChromeEx(text, src, tgt, readTimeoutMs);
        } catch (IOException e) {
            throw new IOException(firstError.getMessage() + " / fallback: " + e.getMessage(), e);
        }
    }

    private String callGtx(String text, String src, String tgt, int readTimeoutMs) throws IOException {
        String formBody = buildFormBody(text, src, tgt);
        HttpResult response = sendRequest(GTX_ENDPOINT, formBody, readTimeoutMs);
        if (response.statusCode == 429) {
            throw new IOException("Rate limited (HTTP 429)");
        }
        if (response.statusCode != 200) {
            throw new IOException("Google Translate HTTP " + response.statusCode);
        }
        return parseGoogleResponse(response.body);
    }

    private String callChromeEx(String text, String src, String tgt, int readTimeoutMs) throws IOException {
        String formBody = buildFormBody(text, src, tgt);
        HttpResult response = sendRequest(CHROME_EX_ENDPOINT, formBody, readTimeoutMs);
        if (response.statusCode == 429) {
            throw new IOException("Rate limited (HTTP 429)");
        }
        if (response.statusCode != 200) {
            throw new IOException("Google Translate fallback HTTP " + response.statusCode);
        }
        return parseChromeExResponse(response.body);
    }

    private static String buildFormBody(String text, String src, String tgt) throws IOException {
        return "sl=" + URLEncoder.encode(src, "UTF-8")
                + "&tl=" + URLEncoder.encode(tgt, "UTF-8")
                + "&q=" + URLEncoder.encode(text, "UTF-8");
    }

    private static HttpResult sendRequest(String baseEndpoint, String formBody, int readTimeoutMs) throws IOException {
        boolean useGet = formBody.length() <= MAX_GET_QUERY_LENGTH;
        String targetUrl = baseEndpoint;
        if (useGet) {
            String separator = baseEndpoint.indexOf('?') < 0 ? "?" : "&";
            targetUrl = baseEndpoint + separator + formBody;
        }

        HttpURLConnection conn = (HttpURLConnection) new URL(targetUrl).openConnection();
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(readTimeoutMs);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "application/json,text/plain,*/*");

        try {
            if (useGet) {
                conn.setRequestMethod("GET");
            } else {
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                byte[] payload = formBody.getBytes(StandardCharsets.UTF_8);
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                conn.setRequestProperty("Content-Length", Integer.toString(payload.length));
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(payload);
                }
            }

            int status = conn.getResponseCode();
            InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String body = stream != null ? readUtf8(stream) : "";
            return new HttpResult(status, body);
        } finally {
            conn.disconnect();
        }
    }

    private static String readUtf8(InputStream in) throws IOException {
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = stream.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static final class HttpResult {
        final int statusCode;
        final String body;

        HttpResult(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }

    private static boolean isRetryableStatus(IOException e) {
        if (e instanceof SocketTimeoutException) return true;
        String msg = e.getMessage();
        if (msg == null) return false;
        return msg.contains("429")
                || msg.contains("403")
                || msg.contains("500")
                || msg.contains("502")
                || msg.contains("503")
                || msg.contains("504")
                || msg.contains("Unexpected Google Translate");
    }

    public static String parseGoogleResponse(String body) throws IOException {
        JsonElement root = parseJson(body, "Unexpected Google Translate response");
        if (!root.isJsonArray()) {
            throw new IOException("Unexpected Google Translate response");
        }
        JsonArray rootArr = root.getAsJsonArray();
        if (rootArr.size() == 0 || !rootArr.get(0).isJsonArray()) {
            throw new IOException("Unexpected Google Translate response");
        }
        JsonArray segments = rootArr.get(0).getAsJsonArray();
        StringBuilder sb = new StringBuilder();
        for (JsonElement segment : segments) {
            if (segment != null && segment.isJsonArray() && segment.getAsJsonArray().size() > 0) {
                JsonElement part = segment.getAsJsonArray().get(0);
                if (part != null && part.isJsonPrimitive()) {
                    sb.append(part.getAsString());
                }
            }
        }
        return sb.toString();
    }

    public static String parseChromeExResponse(String body) throws IOException {
        JsonElement root = parseJson(body, "Unexpected Google Translate fallback response");
        if (root.isJsonObject()) {
            JsonObject obj = root.getAsJsonObject();
            JsonElement sentencesElem = obj.get("sentences");
            if (sentencesElem == null || !sentencesElem.isJsonArray() || sentencesElem.getAsJsonArray().size() == 0) {
                throw new IOException("Empty Google Translate sentences response");
            }
            StringBuilder sb = new StringBuilder();
            for (JsonElement elem : sentencesElem.getAsJsonArray()) {
                if (elem != null && elem.isJsonObject() && elem.getAsJsonObject().has("trans")) {
                    JsonElement trans = elem.getAsJsonObject().get("trans");
                    if (trans != null && trans.isJsonPrimitive()) {
                        sb.append(trans.getAsString());
                    }
                }
            }
            return sb.toString();
        }
        if (root.isJsonArray()) {
            JsonArray arr = root.getAsJsonArray();
            if (arr.size() == 0) {
                throw new IOException("Empty Google Translate array response");
            }
            JsonElement first = arr.get(0);
            if (first != null && first.isJsonPrimitive()) {
                return first.getAsString();
            }
            if (first != null && first.isJsonArray() && first.getAsJsonArray().size() > 0) {
                JsonElement nested = first.getAsJsonArray().get(0);
                if (nested != null && nested.isJsonPrimitive()) {
                    return nested.getAsString();
                }
            }
        }
        if (root.isJsonPrimitive()) {
            return root.getAsString();
        }
        throw new IOException("Unexpected Google Translate fallback response");
    }

    @SuppressWarnings("deprecation")
    private static JsonElement parseJson(String body, String errorMessage) throws IOException {
        if (body == null || body.trim().isEmpty()) {
            throw new IOException(errorMessage);
        }
        try {
            return new JsonParser().parse(body);
        } catch (JsonParseException e) {
            throw new IOException(errorMessage, e);
        }
    }
}
