package com.anytranslation.translation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class TranslatorClient {
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final int MAX_GET_QUERY_LENGTH = 1600;
    private static final URI GTX_ENDPOINT =
            URI.create("https://translate.googleapis.com/translate_a/single?client=gtx&dt=t");
    private static final URI CHROME_EX_ENDPOINT =
            URI.create("https://clients5.google.com/translate_a/t?client=dict-chrome-ex");

    private final HttpClient httpClient;

    public TranslatorClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public String translate(
            String text,
            String sourceLang,
            String targetLang,
            int timeoutSeconds
    ) throws IOException, InterruptedException {
        if (text == null || text.isEmpty()) return "";
        String src = (sourceLang == null || sourceLang.isBlank()) ? "auto" : sourceLang.trim();
        String tgt = (targetLang == null || targetLang.isBlank()) ? "ja" : targetLang.trim();
        Duration timeout = Duration.ofSeconds(Math.clamp(timeoutSeconds, 2, 30));

        // Try Google's Chrome extension endpoint first when gtx is rate-limited, and vice versa.
        IOException firstError;
        try {
            return callGtx(text, src, tgt, timeout);
        } catch (IOException e) {
            firstError = e;
            if (!isRetryableStatus(e)) {
                throw e;
            }
        }

        try {
            return callChromeEx(text, src, tgt, timeout);
        } catch (IOException e) {
            throw new IOException(firstError.getMessage() + " / fallback: " + e.getMessage(), e);
        }
    }

    private String callGtx(String text, String src, String tgt, Duration timeout)
            throws IOException, InterruptedException {
        String formBody = "sl=" + URLEncoder.encode(src, StandardCharsets.UTF_8)
                + "&tl=" + URLEncoder.encode(tgt, StandardCharsets.UTF_8)
                + "&q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);

        HttpRequest request = buildRequest(GTX_ENDPOINT, formBody, timeout);
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() == 429) {
            throw new IOException("Rate limited (HTTP 429)");
        }
        if (response.statusCode() != 200) {
            throw new IOException("Google Translate HTTP " + response.statusCode());
        }
        return parseGoogleResponse(response.body());
    }

    private String callChromeEx(String text, String src, String tgt, Duration timeout)
            throws IOException, InterruptedException {
        String formBody = "sl=" + URLEncoder.encode(src, StandardCharsets.UTF_8)
                + "&tl=" + URLEncoder.encode(tgt, StandardCharsets.UTF_8)
                + "&q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);

        HttpRequest request = buildRequest(CHROME_EX_ENDPOINT, formBody, timeout);
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() == 429) {
            throw new IOException("Rate limited (HTTP 429)");
        }
        if (response.statusCode() != 200) {
            throw new IOException("Google Translate fallback HTTP " + response.statusCode());
        }
        return parseChromeExResponse(response.body());
    }

    private static HttpRequest buildRequest(URI baseEndpoint, String formBody, Duration timeout) {
        if (formBody.length() <= MAX_GET_QUERY_LENGTH) {
            String separator = baseEndpoint.getQuery() == null ? "?" : "&";
            return HttpRequest.newBuilder()
                    .uri(URI.create(baseEndpoint + separator + formBody))
                    .timeout(timeout)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json,text/plain,*/*")
                    .GET()
                    .build();
        }
        return HttpRequest.newBuilder()
                .uri(baseEndpoint)
                .timeout(timeout)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json,text/plain,*/*")
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
                .build();
    }

    private static boolean isRetryableStatus(IOException e) {
        if (e instanceof HttpTimeoutException) return true;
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
        if (rootArr.isEmpty() || !rootArr.get(0).isJsonArray()) {
            throw new IOException("Unexpected Google Translate response");
        }
        JsonArray segments = rootArr.get(0).getAsJsonArray();
        StringBuilder sb = new StringBuilder();
        for (JsonElement segment : segments) {
            if (segment != null && segment.isJsonArray() && !segment.getAsJsonArray().isEmpty()) {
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
            if (sentencesElem == null || !sentencesElem.isJsonArray() || sentencesElem.getAsJsonArray().isEmpty()) {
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
            if (arr.isEmpty()) {
                throw new IOException("Empty Google Translate array response");
            }
            JsonElement first = arr.get(0);
            if (first != null && first.isJsonPrimitive()) {
                return first.getAsString();
            }
            if (first != null && first.isJsonArray() && !first.getAsJsonArray().isEmpty()) {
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

    private static JsonElement parseJson(String body, String errorMessage) throws IOException {
        if (body == null || body.isBlank()) {
            throw new IOException(errorMessage);
        }
        try {
            return JsonParser.parseString(body);
        } catch (JsonParseException e) {
            throw new IOException(errorMessage, e);
        }
    }
}
