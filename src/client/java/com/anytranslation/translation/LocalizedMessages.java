package com.anytranslation.translation;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Provides status and hint strings (such as "[Translating...]" or "[Press Left Alt to translate]")
 * localized to the active translation target language rather than only Minecraft's UI language.
 */
public final class LocalizedMessages {
    private record Bundle(
            String pressToTranslate,
            String pressToRestore,
            String translating,
            String failed,
            String error
    ) {
    }

    private static final Bundle DEFAULT_EN = new Bundle(
            "[Press %s to translate]",
            "[Press %s to show original]",
            "[Translating...]",
            "[Translation failed: %s]",
            "Translation error: %s"
    );

    private static final Map<String, Bundle> BUNDLES = buildBundles();

    private LocalizedMessages() {
    }

    private static Map<String, Bundle> buildBundles() {
        Map<String, Bundle> map = new HashMap<>();
        map.put("en", DEFAULT_EN);
        map.put("ja", new Bundle(
                "[%s で翻訳]",
                "[%s で原文表示]",
                "[翻訳中...]",
                "[翻訳失敗: %s]",
                "翻訳エラー: %s"
        ));
        map.put("zh-cn", new Bundle(
                "[按 %s 翻译]",
                "[按 %s 显示原文]",
                "[翻译中...]",
                "[翻译失败: %s]",
                "翻译错误: %s"
        ));
        map.put("zh-tw", new Bundle(
                "[按 %s 翻譯]",
                "[按 %s 顯示原文]",
                "[翻譯中...]",
                "[翻譯失敗: %s]",
                "翻譯錯誤: %s"
        ));
        map.put("ko", new Bundle(
                "[%s 키로 번역]",
                "[%s 키로 원문 보기]",
                "[번역 중...]",
                "[번역 실패: %s]",
                "번역 오류: %s"
        ));
        map.put("es", new Bundle(
                "[Pulsa %s para traducir]",
                "[Pulsa %s para ver el original]",
                "[Traduciendo...]",
                "[Error de traducción: %s]",
                "Error de traducción: %s"
        ));
        map.put("fr", new Bundle(
                "[Appuyez sur %s pour traduire]",
                "[Appuyez sur %s pour voir l'original]",
                "[Traduction en cours...]",
                "[Échec de la traduction : %s]",
                "Erreur de traduction : %s"
        ));
        map.put("de", new Bundle(
                "[%s zum Übersetzen drücken]",
                "[%s für Original drücken]",
                "[Übersetze...]",
                "[Übersetzung fehlgeschlagen: %s]",
                "Übersetzungsfehler: %s"
        ));
        map.put("pt", new Bundle(
                "[Pressione %s para traduzir]",
                "[Pressione %s para ver o original]",
                "[Traduzindo...]",
                "[Falha na tradução: %s]",
                "Erro de tradução: %s"
        ));
        map.put("ru", new Bundle(
                "[Нажмите %s для перевода]",
                "[Нажмите %s для оригинала]",
                "[Перевод...]",
                "[Ошибка перевода: %s]",
                "Ошибка перевода: %s"
        ));
        map.put("it", new Bundle(
                "[Premi %s per tradurre]",
                "[Premi %s per l'originale]",
                "[Traduzione in corso...]",
                "[Traduzione non riuscita: %s]",
                "Errore di traduzione: %s"
        ));
        map.put("nl", new Bundle(
                "[Druk op %s om te vertalen]",
                "[Druk op %s voor het origineel]",
                "[Vertalen...]",
                "[Vertaling mislukt: %s]",
                "Vertaalfout: %s"
        ));
        map.put("pl", new Bundle(
                "[Naciśnij %s, aby przetłumaczyć]",
                "[Naciśnij %s, aby pokazać oryginał]",
                "[Tłumaczenie...]",
                "[Tłumaczenie nie powiodło się: %s]",
                "Błąd tłumaczenia: %s"
        ));
        map.put("tr", new Bundle(
                "[Çevirmek için %s tuşuna basın]",
                "[Orijinali görmek için %s tuşuna basın]",
                "[Çevriliyor...]",
                "[Çeviri başarısız: %s]",
                "Çeviri hatası: %s"
        ));
        map.put("uk", new Bundle(
                "[Натисніть %s для перекладу]",
                "[Натисніть %s для оригіналу]",
                "[Переклад...]",
                "[Помилка перекладу: %s]",
                "Помилка перекладу: %s"
        ));
        map.put("vi", new Bundle(
                "[Nhấn %s để dịch]",
                "[Nhấn %s để xem bản gốc]",
                "[Đang dịch...]",
                "[Dịch thất bại: %s]",
                "Lỗi dịch: %s"
        ));
        map.put("th", new Bundle(
                "[กด %s เพื่อแปล]",
                "[กด %s เพื่อดูต้นฉบับ]",
                "[กำลังแปล...]",
                "[แปลไม่สำเร็จ: %s]",
                "ข้อผิดพลาดในการแปล: %s"
        ));
        map.put("id", new Bundle(
                "[Tekan %s untuk menerjemahkan]",
                "[Tekan %s untuk melihat asli]",
                "[Menerjemahkan...]",
                "[Terjemahan gagal: %s]",
                "Kesalahan terjemahan: %s"
        ));
        map.put("ar", new Bundle(
                "[اضغط %s للترجمة]",
                "[اضغط %s لعرض الأصل]",
                "[جارٍ الترجمة...]",
                "[فشلت الترجمة: %s]",
                "خطأ في الترجمة: %s"
        ));
        map.put("hi", new Bundle(
                "[अनुवाद के लिए %s दबाएँ]",
                "[मूल देखने के लिए %s दबाएँ]",
                "[अनुवाद हो रहा है...]",
                "[अनुवाद विफल: %s]",
                "अनुवाद त्रुटि: %s"
        ));
        map.put("sv", new Bundle(
                "[Tryck på %s för att översätta]",
                "[Tryck på %s för original]",
                "[Översätter...]",
                "[Översättning misslyckades: %s]",
                "Översättningsfel: %s"
        ));
        map.put("cs", new Bundle(
                "[Stiskněte %s pro překlad]",
                "[Stiskněte %s pro originál]",
                "[Překládání...]",
                "[Překlad selhal: %s]",
                "Chyba překladu: %s"
        ));
        map.put("hu", new Bundle(
                "[Nyomd meg a(z) %s gombot a fordításhoz]",
                "[Nyomd meg a(z) %s gombot az eredetihez]",
                "[Fordítás...]",
                "[Fordítás sikertelen: %s]",
                "Fordítási hiba: %s"
        ));
        map.put("fi", new Bundle(
                "[Käännä painamalla %s]",
                "[Näytä alkuperäinen painamalla %s]",
                "[Käännetään...]",
                "[Käännös epäonnistui: %s]",
                "Käännösvirhe: %s"
        ));
        map.put("da", new Bundle(
                "[Tryk på %s for at oversætte]",
                "[Tryk på %s for original]",
                "[Oversætter...]",
                "[Oversættelse mislykkedes: %s]",
                "Oversættelsesfejl: %s"
        ));
        map.put("no", new Bundle(
                "[Trykk på %s for å oversette]",
                "[Trykk på %s for original]",
                "[Oversetter...]",
                "[Oversettelse mislyktes: %s]",
                "Oversettelsesfeil: %s"
        ));
        map.put("el", new Bundle(
                "[Πατήστε %s για μετάφραση]",
                "[Πατήστε %s για το πρωτότυπο]",
                "[Μετάφραση...]",
                "[Αποτυχία μετάφρασης: %s]",
                "Σφάλμα μετάφρασης: %s"
        ));
        map.put("he", new Bundle(
                "[לחץ על %s לתרגום]",
                "[לחץ על %s להצגת המקור]",
                "[מתרגם...]",
                "[התרגום נכשל: %s]",
                "שגיאת תרגום: %s"
        ));
        map.put("ro", new Bundle(
                "[Apasă %s pentru traducere]",
                "[Apasă %s pentru original]",
                "[Se traduce...]",
                "[Traducere eșuată: %s]",
                "Eroare de traducere: %s"
        ));
        map.put("ms", new Bundle(
                "[Tekan %s untuk terjemah]",
                "[Tekan %s untuk tunjuk asal]",
                "[Menterjemah...]",
                "[Terjemahan gagal: %s]",
                "Ralat terjemahan: %s"
        ));
        map.put("tl", new Bundle(
                "[Pindutin ang %s para isalin]",
                "[Pindutin ang %s para ipakita ang orihinal]",
                "[Isinasalin...]",
                "[Nabigo ang pagsasalin: %s]",
                "Error sa pagsasalin: %s"
        ));
        return Map.copyOf(map);
    }

    public static boolean hasExplicitBundle(String targetLang) {
        if (targetLang == null || targetLang.isBlank()) return false;
        String normalized = targetLang.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        return BUNDLES.containsKey(normalized);
    }

    private static Bundle resolveBundle(String targetLang) {
        if (targetLang == null || targetLang.isBlank()) {
            return DEFAULT_EN;
        }
        String normalized = targetLang.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        Bundle exact = BUNDLES.get(normalized);
        if (exact != null) return exact;

        if (normalized.startsWith("zh-hk") || normalized.startsWith("zh-hant")) {
            return BUNDLES.get("zh-tw");
        }
        if (normalized.startsWith("zh")) {
            return BUNDLES.get("zh-cn");
        }

        int dash = normalized.indexOf('-');
        if (dash > 0) {
            Bundle primary = BUNDLES.get(normalized.substring(0, dash));
            if (primary != null) return primary;
        }
        return DEFAULT_EN;
    }

    public static String pressToTranslate(String targetLang, String keyName) {
        return String.format(Locale.ROOT, resolveBundle(targetLang).pressToTranslate(), keyName);
    }

    public static String pressToRestore(String targetLang, String keyName) {
        return String.format(Locale.ROOT, resolveBundle(targetLang).pressToRestore(), keyName);
    }

    public static String translating(String targetLang) {
        return resolveBundle(targetLang).translating();
    }

    public static String failed(String targetLang, String reason) {
        return String.format(Locale.ROOT, resolveBundle(targetLang).failed(), reason);
    }

    public static String error(String targetLang, String reason) {
        return String.format(Locale.ROOT, resolveBundle(targetLang).error(), reason);
    }
}
