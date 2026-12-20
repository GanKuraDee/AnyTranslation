package com.anytranslation.util;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lightweight logging facade so the Java 8 core module has zero runtime dependency
 * on either Log4j (MC 1.8.9) or SLF4J (MC 26.x).
 */
public final class ModLog {
    public interface Backend {
        void info(String message);

        void warn(String message);

        void error(String message, Throwable error);
    }

    private static final Logger JUL = Logger.getLogger("AnyTranslation");

    private static volatile Backend backend = new Backend() {
        @Override
        public void info(String message) {
            JUL.info(message);
        }

        @Override
        public void warn(String message) {
            JUL.warning(message);
        }

        @Override
        public void error(String message, Throwable error) {
            JUL.log(Level.SEVERE, message, error);
        }
    };

    private ModLog() {
    }

    public static void setBackend(Backend customBackend) {
        if (customBackend != null) {
            backend = customBackend;
        }
    }

    public static void info(String message) {
        backend.info(message);
    }

    public static void warn(String message) {
        backend.warn(message);
    }

    public static void error(String message, Throwable error) {
        backend.error(message, error);
    }
}
