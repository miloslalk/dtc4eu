package eu.dtc4eu.common;

/** Interface languages the frontend ships (frontend/src/lib/i18n.ts); users.preferred_lang holds one of them. */
public final class Languages {

    /** Validation pattern for a language code. */
    public static final String CODES = "en|it|sr-Latn|pt|lt|tr|pl";

    private Languages() {
    }
}
