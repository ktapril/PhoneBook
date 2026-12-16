package com.example.phonebook.model;

import com.google.i18n.phonenumbers.PhoneNumberUtil;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Страна из полного списка поддерживаемых регионов libphonenumber. */
public final class Country {

    private static List<Country> cache;

    private final String regionCode;
    private final int callingCode;
    private final String displayName;
    private final String flag;

    private Country(String regionCode, int callingCode, String displayName, String flag) {
        this.regionCode = regionCode;
        this.callingCode = callingCode;
        this.displayName = displayName;
        this.flag = flag;
    }

    public String getRegionCode() {
        return regionCode;
    }

    public int getCallingCode() {
        return callingCode;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getFlag() {
        return flag;
    }

    public static Country forRegion(String region) {
        PhoneNumberUtil util = PhoneNumberUtil.getInstance();

        String code = (region == null || region.trim().isEmpty())
                ? "RU"
                : region.trim().toUpperCase(Locale.ROOT);

        String name = new Locale("", code).getDisplayCountry(new Locale("ru"));

        if (name == null || name.trim().isEmpty() || name.equals(code)) {
            name = code;
        }

        return new Country(
                code,
                util.getCountryCodeForRegion(code),
                name,
                flagOf(code)
        );
    }

    /** Полный список поддерживаемых стран, отсортированный по русскому названию. */
    public static synchronized List<Country> all() {
        if (cache == null) {
            List<Country> list = new ArrayList<>();

            for (String region : PhoneNumberUtil.getInstance().getSupportedRegions()) {
                if (region == null
                        || region.length() != 2
                        || "001".equals(region)
                        || "ZZ".equals(region)) {
                    continue;
                }

                Country country = forRegion(region);

                if (country.callingCode > 0) {
                    list.add(country);
                }
            }

            Collator collator = Collator.getInstance(new Locale("ru"));

            Collections.sort(list, (a, b) ->
                    collator.compare(a.displayName, b.displayName));

            cache = Collections.unmodifiableList(list);
        }

        return cache;
    }

    /** Поиск по названию страны, телефонному коду или коду региона. */
    public boolean matches(String query) {
        if (query == null || query.trim().isEmpty()) {
            return true;
        }

        String q = query.trim().toLowerCase(new Locale("ru"));
        String code = String.valueOf(callingCode);

        return displayName.toLowerCase(new Locale("ru")).contains(q)
                || ("+" + code).contains(q)
                || code.startsWith(q.replace("+", ""))
                || regionCode.toLowerCase(Locale.ROOT).startsWith(q);
    }

    private static String flagOf(String region) {
        StringBuilder result = new StringBuilder();

        for (char c : region.toUpperCase(Locale.ROOT).toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                result.appendCodePoint(0x1F1E6 + (c - 'A'));
            }
        }

        return result.toString();
    }
}