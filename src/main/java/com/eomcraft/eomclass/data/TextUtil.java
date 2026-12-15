package com.eomcraft.eomclass.data;

import com.google.gson.JsonElement;
import net.minecraft.network.chat.Component;

public final class TextUtil {
    private TextUtil() {
    }

    /** {@code &a} 같은 색 코드를 § 코드로 바꾼다. */
    public static String colorCodes(String s) {
        if (s == null || s.indexOf('&') < 0) {
            return s == null ? "" : s;
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '&' && i + 1 < s.length() && "0123456789abcdefklmnorABCDEFKLMNOR".indexOf(s.charAt(i + 1)) >= 0) {
                out.append('§');
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }

    /** 문자열(&색 코드), 번역 키({@code {"translate":...}}), JSON 텍스트 컴포넌트를 모두 받는다. */
    public static Component text(JsonElement el) {
        if (el == null || el.isJsonNull()) {
            return Component.empty();
        }
        if (el.isJsonPrimitive()) {
            return Component.literal(colorCodes(el.getAsString()));
        }
        try {
            Component c = Component.Serializer.fromJson(el);
            return c == null ? Component.empty() : c;
        } catch (Exception e) {
            return Component.literal(el.toString());
        }
    }

    /** 틱 수 또는 {@code 90s}, {@code 2m}, {@code 1m30s}, {@code 1h}. 해석 못 하면 0. */
    public static int parseDuration(JsonElement el) {
        if (el == null || el.isJsonNull()) {
            return 0;
        }
        try {
            if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                return Math.max(0, el.getAsInt());
            }
            String s = el.getAsString().trim().toLowerCase();
            if (s.isEmpty()) {
                return 0;
            }
            if (s.chars().allMatch(Character::isDigit)) {
                return Integer.parseInt(s);
            }
            int ticks = 0;
            int num = 0;
            boolean any = false;
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (Character.isDigit(ch)) {
                    num = num * 10 + (ch - '0');
                    any = true;
                } else if (any) {
                    switch (ch) {
                        case 'h' -> ticks += num * 72000;
                        case 'm' -> ticks += num * 1200;
                        case 's' -> ticks += num * 20;
                        case 't' -> ticks += num;
                        default -> {
                            return 0;
                        }
                    }
                    num = 0;
                    any = false;
                }
            }
            return ticks + (any ? num : 0);
        } catch (Exception e) {
            return 0;
        }
    }
}
