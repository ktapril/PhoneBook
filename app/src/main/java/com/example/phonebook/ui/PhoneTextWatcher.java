package com.example.phonebook.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import com.google.i18n.phonenumbers.AsYouTypeFormatter;
import com.google.i18n.phonenumbers.PhoneNumberUtil;

public final class PhoneTextWatcher implements TextWatcher {

    public interface Listener {
        void onRegionAutoDetected(String regionCode);
        void onSuggestion(String regionOrNull);
    }

    private final EditText editText;
    private final Listener listener;
    private final PhoneNumberUtil util = PhoneNumberUtil.getInstance();

    private String regionCode;
    private boolean formatting;
    private boolean deletionWithoutDigits;

    public PhoneTextWatcher(EditText editText, String initialRegion, Listener listener) {
        this.editText = editText;
        this.regionCode = (initialRegion == null || initialRegion.trim().isEmpty())
                ? PhoneNumbers.DEFAULT_REGION
                : initialRegion.trim().toUpperCase(java.util.Locale.ROOT);
        this.listener = listener;
    }

    public String getRegionCode() {
        return regionCode;
    }

    /** Ручная смена страны: переформатировать, сохранив цифры и курсор. */
    public void setRegion(String region) {
        if (region == null || region.equals(regionCode)) return;
        regionCode = region;
        formatNow();
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        deletionWithoutDigits = false;

        if (count > after) {
            CharSequence removed = s.subSequence(
                    start,
                    Math.min(start + count, s.length())
            );
            deletionWithoutDigits = !containsSignificant(removed);
        }
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        // Содержимое EditText здесь не изменяем.
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (formatting) return;

        if (deletionWithoutDigits) {
            deletionWithoutDigits = false;
            detect(extractSignificant(s.toString()));
            return;
        }

        formatNow();
    }

    private void formatNow() {
        String raw = editText.getText().toString();
        int cursor = Math.max(editText.getSelectionStart(), 0);
        int sigBefore = countSignificant(raw, cursor);
        String input = extractSignificant(raw);

        if (input.isEmpty()) {
            if (listener != null) listener.onSuggestion(null);
            return;
        }

        AsYouTypeFormatter formatter = util.getAsYouTypeFormatter(regionCode);
        String out = "";

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            out = (i + 1 == sigBefore)
                    ? formatter.inputDigitAndRememberPosition(c)
                    : formatter.inputDigit(c);
        }

        int newCursor = sigBefore == 0
                ? 0
                : Math.min(formatter.getRememberedPosition(), out.length());

        if (!out.equals(raw)) {
            formatting = true;
            try {
                editText.setText(out);
                editText.setSelection(Math.min(newCursor, out.length()));
            } finally {
                formatting = false;
            }
        } else if (editText.getSelectionStart() != newCursor) {
            editText.setSelection(newCursor);
        }

        detect(input);
    }

    private void detect(String input) {
        if (listener == null) return;

        if (input.startsWith("+")) {
            String detectedRegion = PhoneNumbers.resolveRegionForPlus(input);

            if (detectedRegion != null && !detectedRegion.equals(regionCode)) {
                regionCode = detectedRegion;
                listener.onRegionAutoDetected(detectedRegion);
            }

            listener.onSuggestion(null);
        } else {
            listener.onSuggestion(
                    PhoneNumbers.suggestRegionForNational(input, regionCode)
            );
        }
    }

    private static String extractSignificant(String raw) {
        String trimmed = raw.trim();
        StringBuilder result = new StringBuilder(
                trimmed.startsWith("+") ? "+" : ""
        );

        for (char c : trimmed.toCharArray()) {
            if (c >= '0' && c <= '9') {
                result.append(c);
            }
        }

        return result.toString();
    }

    private static int countSignificant(String raw, int end) {
        int count = 0;
        boolean seen = false;

        for (int i = 0; i < end && i < raw.length(); i++) {
            char c = raw.charAt(i);

            if (c >= '0' && c <= '9') {
                count++;
                seen = true;
            } else if (c == '+' && !seen) {
                count++;
                seen = true;
            }
        }

        return count;
    }

    private static boolean containsSignificant(CharSequence text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if ((c >= '0' && c <= '9') || c == '+') {
                return true;
            }
        }

        return false;
    }
}