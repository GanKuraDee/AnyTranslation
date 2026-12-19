package com.anytranslation.translation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

public class TranslatorClient {
    private static final String USER_AGENT = "AnyTranslation-MinecraftMod/1.0";
    private final HttpClient httpClient;

    public TranslatorClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public String translate(
            TranslationProvider provider,
            String text,
            String sourceLang,
            String targetLang,
            String apiKey,
            int timeoutSeconds
    ) throws IOException, InterruptedException {
        if (text == null || text.isEmpty()) return "";
        String src = normalizeSourceLang(sourceLang);
        String tgt = normalizeTargetLang(targetLang);
        Duration timeout = Duration.ofSeconds(Math.clamp(timeoutSeconds, 2, 30));

        return switch (provider) {
            case GOOGLE -> translateGoogle(text, src, tgt, timeout);
            case DEEPL_FREE -> translateDeepL("https://api-free.deepl.com/v2/translate", text, src, tgt, apiKey, timeout);
            case DEEPL_PRO -> translateDeepL("https://api.deepl.com/v2/translate", text, src, tgt, apiKey, timeout);
            case MYMEMORY -> translateMyMemory(text, src, tgt, timeout);
        };
    }

    private String translateGoogle(String text, String src, String tgt, Duration timeout)
            throws IOException, InterruptedException {
        String formBody = "sl=" + URLEncoder.encode(src, StandardCharsets.UTF_8)
                + "&tl=" + URLEncoder.encode(tgt, StandardCharsets.UTF_8)
                + "&q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://translate.googleapis.com/translate_a/single?client=gtx&dt=t"))
                .timeout(timeout)
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() == 429) {
            throw new IOException("Rate limited (HTTP 429)");
        }
        if (response.statusCode() != 200) {
            throw new IOException("Google Translate HTTP " + response.statusCode());
        }
        return parseGoogleResponse(response.body());
    }

    private String translateDeepL(String endpoint, String text, String src, String tgt, String apiKey, Duration timeout)
            throws IOException, InterruptedException {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IOException("DeepL API key is not configured");
        }

        StringBuilder body = new StringBuilder();
        body.append("text=").append(URLEncoder.encode(text, StandardCharsets.UTF_8));
        body.append("&target_lang=").append(URLEncoder.encode(toDeepLLang(tgt, false), StandardCharsets.UTF_8));
        if (!"auto".equalsIgnoreCase(src)) {
            body.append("&source_lang=").append(URLEncoder.encode(toDeepLLang(src, true), StandardCharsets.UTF_8));
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(timeout)
                .header("Authorization", "DeepL-Auth-Key " + apiKey.trim())
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("User-Agent", USER_AGENT)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("DeepL HTTP " + response.statusCode());
        }
        return parseDeepLResponse(response.body());
    }

    private String translateMyMemory(String text, String src, String tgt, Duration timeout)
            throws IOException, InterruptedException {
        String sourcePair = "auto".equalsIgnoreCase(src) ? "en" : src;
        String langPair = sourcePair + "|" + tgt;
        String url = "https://api.mymemory.translated.net/get?q="
                + URLEncoder.encode(text, StandardCharsets.UTF_8)
                + "&langpair=" + URLEncoder.encode(langPair, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(timeout)
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("MyMemory HTTP " + response.statusCode());
        }
        return parseMyMemoryResponse(response.body());
    }

    public static String parseGoogleResponse(String body) throws IOException {
        JsonElement root = JsonParser.parseString(body);
        if (!root.isJsonArray()) {
            throw new IOException("Unexpected Google Translate response");
        }
        JsonArray segments = root.getAsJsonArray().get(0).getAsJsonArray();
        StringBuilder sb = new StringBuilder();
        for (JsonElement segment : segments) {
            if (segment.isJsonArray() && !segment.getAsJsonArray().isEmpty()) {
                JsonElement part = segment.getAsJsonArray().get(0);
                if (!part.isJsonNull()) {
                    sb.append(part.getAsString());
                }
            }
        }
        return sb.toString();
    }

    public static String parseDeepLResponse(String body) throws IOException {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonArray translations = root.getAsJsonArray("translations");
        if (translations == null || translations.isEmpty()) {
            throw new IOException("Empty DeepL translations response");
        }
        return translations.get(0).getAsJsonObject().get("text").getAsString();
    }

    public static String parseMyMemoryResponse(String body) throws IOException {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonObject responseData = root.getAsJsonObject("responseData");
        if (responseData == null || !responseData.has("translatedText") || responseData.get("translatedText").isJsonNull()) {
            throw new IOException("Empty MyMemory response");
        }
        return responseData.get("translatedText").getAsString();
    }

    private static String normalizeSourceLang(String sourceLang) {
        if (sourceLang == null || sourceLang.isBlank()) return "auto";
        return sourceLang.trim();
    }

    private static String normalizeTargetLang(String targetLang) {
        if (targetLang == null || targetLang.isBlank()) return "ja";
        return targetLang.trim();
    }

    static String toDeepLLang(String lang, boolean isSource) {
        String normalized = lang.trim().toUpperCase(Locale.ROOT).replace('_', '-');
        if (isSource) {
            int dash = normalized.indexOf('-');
            if (dash > 0) {
                normalized = normalized.substring(0, dash);
            }
            return normalized;
        }
        return switch (normalized) {
            case "EN" -> "EN-US";
            case "ZH", "ZH-CN" -> "ZH-HANS";
            case "ZH-TW" -> "ZH-HANT";
            case "PT" -> "PT-BR";
            default -> normalized;
        };
    }
}
