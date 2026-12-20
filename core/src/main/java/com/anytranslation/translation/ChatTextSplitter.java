package com.anytranslation.translation;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Separates chat sender headers (e.g. {@code <Steve> }, {@code Party > [MVP+] Alice: })
 * from the message body so translators don't garble usernames, ranks, or channel tags.
 */
public final class ChatTextSplitter {
    private static final Pattern VANILLA_CHAT = Pattern.compile("^(<[^>]{1,32}>\\s+)(.+)$", Pattern.DOTALL);
    private static final Pattern CHANNEL_RANK_CHAT = Pattern.compile(
            "^((?:(?:Party|Guild|Officer|Co-op|All|Team|Shout)\\s*>\\s*|(?:From|To)(?:\\s*>)?\\s+)(?:(?:\\[[^\\]]{1,24}\\]|[^A-Za-z0-9\\s:\\[\\]]{1,4})\\s+)*[A-Za-z0-9_]{2,20}(?:\\s*(?:\\[[^\\]]{1,24}\\]|[^A-Za-z0-9\\s:\\[\\]]{1,4}))*:\\s+)(.+)$",
            Pattern.DOTALL
    );
    private static final Pattern RANK_CHAT = Pattern.compile(
            "^((?:\\[[^\\]]{1,24}\\]\\s*(?:[^A-Za-z0-9\\s:\\[\\]]{1,4}\\s+)*)+[A-Za-z0-9_]{2,20}(?:\\s*(?:\\[[^\\]]{1,24}\\]|[^A-Za-z0-9\\s:\\[\\]]{1,4}))*:\\s+)(.+)$",
            Pattern.DOTALL
    );

    private ChatTextSplitter() {
    }

    public static final class SplitChat {
        private final String prefix;
        private final String body;

        public SplitChat(String prefix, String body) {
            this.prefix = prefix;
            this.body = body;
        }

        public String prefix() {
            return prefix;
        }

        public String body() {
            return body;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof SplitChat)) return false;
            SplitChat other = (SplitChat) o;
            return Objects.equals(prefix, other.prefix) && Objects.equals(body, other.body);
        }

        @Override
        public int hashCode() {
            return Objects.hash(prefix, body);
        }
    }

    public static SplitChat split(String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            return new SplitChat("", "");
        }

        Matcher m = CHANNEL_RANK_CHAT.matcher(plainText);
        if (m.matches()) {
            return new SplitChat(m.group(1), m.group(2));
        }

        m = RANK_CHAT.matcher(plainText);
        if (m.matches()) {
            return new SplitChat(m.group(1), m.group(2));
        }

        m = VANILLA_CHAT.matcher(plainText);
        if (m.matches()) {
            return new SplitChat(m.group(1), m.group(2));
        }

        return new SplitChat("", plainText);
    }
}
