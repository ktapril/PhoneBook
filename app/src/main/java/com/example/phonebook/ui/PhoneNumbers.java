package com.example.phonebook.ui;

import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber;

import java.util.Locale;

/** Правила разбора и определения страны. Валидность проверяется через isValidNumber(). */
public final class PhoneNumbers {

    public static final String DEFAULT_REGION = "RU";
    private static final PhoneNumberUtil UTIL = PhoneNumberUtil.getInstance();

    private PhoneNumbers() {}

    /** E.164 или null. Без плюса используется выбранная страна, с плюсом выполняется международный разбор. */
    public static String normalizeToE164(String raw, String regionCode) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) return null;

        String region = (regionCode == null || regionCode.trim().isEmpty())
                ? DEFAULT_REGION
                : regionCode.trim().toUpperCase(Locale.ROOT);

        // Международный номер с плюсом.
        if (trimmed.startsWith("+")) {
            PhoneNumber number = parseOrNull(trimmed, null);
            return number != null && UTIL.isValidNumber(number)
                    ? UTIL.format(number, PhoneNumberUtil.PhoneNumberFormat.E164)
                    : null;
        }

        String digits = trimmed.replaceAll("[^0-9]", "");
        String ownCode = String.valueOf(UTIL.getCountryCodeForRegion(region));

        // Полный номер с кодом выбранной страны, но без плюса.
        // Проверяем до национального разбора.
        if (digits.startsWith(ownCode)) {
            PhoneNumber international = parseOrNull("+" + digits, null);

            if (international != null
                    && UTIL.isValidNumber(international)
                    && region.equals(UTIL.getRegionCodeForNumber(international))) {
                return UTIL.format(
                        international,
                        PhoneNumberUtil.PhoneNumberFormat.E164
                );
            }
        }

        // Национальный номер выбранной страны.
        PhoneNumber national = parseOrNull(trimmed, region);

        if (national != null && UTIL.isValidNumber(national)) {
            return UTIL.format(
                    national,
                    PhoneNumberUtil.PhoneNumberFormat.E164
            );
        }

        return null;
    }

    /** Определяет страну номера с плюсом после полной проверки. */
    public static String resolveRegionForPlus(String raw) {
        if (raw == null || !raw.trim().startsWith("+")) return null;

        PhoneNumber number = parseOrNull(raw.trim(), null);

        if (number == null || !UTIL.isValidNumber(number)) return null;

        String region = UTIL.getRegionCodeForNumber(number);
        return isUserRegion(region) ? region : null;
    }

    /** Предлагает сменить страну, если национальный номер однозначно относится к другой стране. */
    public static String suggestRegionForNational(String digits, String selectedRegion) {
        if (digits == null || digits.length() < 8) return null;

        String selected = (selectedRegion == null || selectedRegion.trim().isEmpty())
                ? DEFAULT_REGION
                : selectedRegion.trim().toUpperCase(Locale.ROOT);

        PhoneNumber current = parseOrNull(digits, selected);

        if (current != null && UTIL.isValidNumber(current)) {
            return null;
        }

        String resolved = null;

        for (String region : UTIL.getSupportedRegions()) {
            if (region.equals(selected)) continue;

            PhoneNumber candidate = parseOrNull(digits, region);

            if (candidate == null || !UTIL.isValidNumber(candidate)) {
                continue;
            }

            String actualRegion = UTIL.getRegionCodeForNumber(candidate);

            if (!region.equals(actualRegion)) {
                continue;
            }

            if (resolved != null && !resolved.equals(region)) {
                return null;
            }

            resolved = region;
        }

        return resolved;
    }

    /** Форматирует сохраненный номер E.164 для отображения. */
    public static String formatInternational(String e164) {
        PhoneNumber number = parseOrNull(e164, null);

        return number == null
                ? (e164 == null ? "" : e164)
                : UTIL.format(
                        number,
                        PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL
                );
    }

    /** Восстанавливает страну по сохраненному номеру E.164. */
    public static String regionFromE164(String e164) {
        PhoneNumber number = parseOrNull(e164, null);
        String region = number == null
                ? null
                : UTIL.getRegionCodeForNumber(number);

        return isUserRegion(region) ? region : DEFAULT_REGION;
    }

    private static boolean isUserRegion(String region) {
        return region != null
                && region.length() == 2
                && !"001".equals(region)
                && !"ZZ".equals(region);
    }

    private static PhoneNumber parseOrNull(String text, String region) {
        try {
            return UTIL.parse(text, region);
        } catch (NumberParseException e) {
            return null;
        }
    }
}