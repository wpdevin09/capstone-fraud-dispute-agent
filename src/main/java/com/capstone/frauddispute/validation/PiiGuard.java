package com.capstone.frauddispute.validation;

import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class PiiGuard {

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern CARD = Pattern.compile("\\b(?:\\d[ -]?){13,19}\\b");
    private static final Pattern PHONE = Pattern.compile("(?<!\\w)\\+?\\d[\\d ()-]{8,}\\d(?!\\w)");

    public boolean containsPii(String text) {
        return text != null && (EMAIL.matcher(text).find() || CARD.matcher(text).find() || PHONE.matcher(text).find());
    }

    public String redact(String text) {
        if (text == null) {
            return null;
        }
        return PHONE.matcher(CARD.matcher(EMAIL.matcher(text).replaceAll("[email]")).replaceAll("[card]")).replaceAll("[phone]");
    }
}
