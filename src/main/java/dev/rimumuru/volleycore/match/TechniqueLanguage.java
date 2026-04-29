package dev.rimumuru.volleycore.match;

public enum TechniqueLanguage {
    ENGLISH("English"),
    RUSSIAN("Russian");

    private final String displayName;

    TechniqueLanguage(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public TechniqueLanguage opposite() {
        return this == ENGLISH ? RUSSIAN : ENGLISH;
    }

    public static TechniqueLanguage fromArgument(String argument) {
        if (argument == null) {
            return null;
        }
        return switch (argument.toLowerCase()) {
            case "en", "eng", "english" -> ENGLISH;
            case "ru", "rus", "russian", "рус", "русский" -> RUSSIAN;
            default -> null;
        };
    }
}
