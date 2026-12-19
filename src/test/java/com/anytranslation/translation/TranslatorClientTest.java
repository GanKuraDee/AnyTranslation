package com.anytranslation.translation;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class TranslatorClientTest {
    @Test
    void parsesGoogleSingleAndMultiSegmentResponses() throws IOException {
        String single = "[[[\"こんにちは世界\",\"Hello world\",null,null,10]],null,\"en\"]";
        assertEquals("こんにちは世界", TranslatorClient.parseGoogleResponse(single));

        String multi = "[[[\"こんにちは、\",\"Hello, \",null,null,1],[\"世界！\",\"world!\",null,null,1]],null,\"en\"]";
        assertEquals("こんにちは、世界！", TranslatorClient.parseGoogleResponse(multi));
    }

    @Test
    void parsesDeepLResponse() throws IOException {
        String json = "{\"translations\":[{\"detected_source_language\":\"EN\",\"text\":\"こんにちは\"}]}";
        assertEquals("こんにちは", TranslatorClient.parseDeepLResponse(json));
    }

    @Test
    void parsesMyMemoryResponse() throws IOException {
        String json = "{\"responseData\":{\"translatedText\":\"おはようございます\"},\"responseStatus\":200}";
        assertEquals("おはようございます", TranslatorClient.parseMyMemoryResponse(json));
    }

    @Test
    void rejectsMalformedResponses() {
        assertThrows(IOException.class, () -> TranslatorClient.parseGoogleResponse("{}"));
        assertThrows(IOException.class, () -> TranslatorClient.parseDeepLResponse("{\"translations\":[]}"));
        assertThrows(IOException.class, () -> TranslatorClient.parseMyMemoryResponse("{}"));
    }

    @Test
    void normalizesDeepLLanguageCodes() {
        assertEquals("EN-US", TranslatorClient.toDeepLLang("en", false));
        assertEquals("EN", TranslatorClient.toDeepLLang("en-US", true));
        assertEquals("ZH-HANS", TranslatorClient.toDeepLLang("zh-CN", false));
        assertEquals("ZH-HANT", TranslatorClient.toDeepLLang("zh_TW", false));
        assertEquals("JA", TranslatorClient.toDeepLLang("ja", false));
    }
}
