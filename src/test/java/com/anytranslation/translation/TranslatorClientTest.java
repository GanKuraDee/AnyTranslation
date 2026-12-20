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
    void parsesChromeExResponseFormats() throws IOException {
        String objJson = "{\"sentences\":[{\"trans\":\"こんにちは、\"},{\"trans\":\"世界！\"}],\"src\":\"en\"}";
        assertEquals("こんにちは、世界！", TranslatorClient.parseChromeExResponse(objJson));

        String arrJson = "[\"おはようございます\"]";
        assertEquals("おはようございます", TranslatorClient.parseChromeExResponse(arrJson));

        String nestedArrJson = "[[\"こんばんは\",\"en\"]]";
        assertEquals("こんばんは", TranslatorClient.parseChromeExResponse(nestedArrJson));
    }

    @Test
    void rejectsMalformedResponses() {
        assertThrows(IOException.class, () -> TranslatorClient.parseGoogleResponse("{}"));
        assertThrows(IOException.class, () -> TranslatorClient.parseGoogleResponse("[]"));
        assertThrows(IOException.class, () -> TranslatorClient.parseGoogleResponse("[null]"));
        assertThrows(IOException.class, () -> TranslatorClient.parseGoogleResponse("<html>Blocked</html>"));
        assertThrows(IOException.class, () -> TranslatorClient.parseChromeExResponse("{\"sentences\":[]}"));
        assertThrows(IOException.class, () -> TranslatorClient.parseChromeExResponse("{\"sentences\":null}"));
        assertThrows(IOException.class, () -> TranslatorClient.parseChromeExResponse("[]"));
        assertThrows(IOException.class, () -> TranslatorClient.parseChromeExResponse("<html>Error</html>"));
    }
}
