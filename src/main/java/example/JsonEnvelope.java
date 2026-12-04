package example;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Minimal JSON reader for the dependency-free client. */
final class JsonEnvelope {
    private final String input;
    private int position;

    private JsonEnvelope(String input) { this.input = input; }

    static boolean ok(String input) throws IOException {
        try {
            JsonEnvelope reader = new JsonEnvelope(input);
            Object value = reader.value();
            reader.whitespace();
            if (reader.position != input.length() || !(value instanceof Map)) throw new IllegalArgumentException();
            Object ok = ((Map<?, ?>) value).get("ok");
            if (!(ok instanceof Boolean)) throw new IllegalArgumentException();
            return (Boolean) ok;
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid Infrai response", e);
        }
    }

    private void whitespace() {
        while (position < input.length() && " \t\r\n".indexOf(input.charAt(position)) >= 0) position++;
    }

    private boolean take(char c) {
        whitespace();
        if (position < input.length() && input.charAt(position) == c) { position++; return true; }
        return false;
    }

    private void require(char c) {
        if (!take(c)) throw new IllegalArgumentException();
    }

    private Object value() {
        whitespace();
        if (position >= input.length()) throw new IllegalArgumentException();
        char c = input.charAt(position);
        if (c == '"') return string();
        if (take('{')) {
            Map<String, Object> object = new HashMap<>();
            if (take('}')) return object;
            do {
                String key = string();
                require(':');
                Object entry = value();
                if (object.containsKey(key)) throw new IllegalArgumentException();
                object.put(key, entry);
            } while (take(','));
            require('}');
            return object;
        }
        if (take('[')) {
            if (!take(']')) {
                do { value(); } while (take(','));
                require(']');
            }
            return new Object();
        }
        for (String literal : new String[]{"true", "false", "null"}) {
            if (input.startsWith(literal, position)) {
                position += literal.length();
                return literal.equals("null") ? null : Boolean.valueOf(literal);
            }
        }
        int start = position;
        if (position < input.length() && input.charAt(position) == '-') position++;
        if (position < input.length() && input.charAt(position) == '0') position++;
        else digits();
        if (position < input.length() && input.charAt(position) == '.') { position++; digits(); }
        if (position < input.length() && "eE".indexOf(input.charAt(position)) >= 0) {
            position++;
            if (position < input.length() && "+-".indexOf(input.charAt(position)) >= 0) position++;
            digits();
        }
        return input.substring(start, position);
    }

    private void digits() {
        int start = position;
        while (position < input.length() && input.charAt(position) >= '0' && input.charAt(position) <= '9') position++;
        if (start == position) throw new IllegalArgumentException();
    }

    private String string() {
        require('"');
        StringBuilder result = new StringBuilder();
        while (position < input.length()) {
            char c = input.charAt(position++);
            if (c == '"') return result.toString();
            if (c < 0x20) throw new IllegalArgumentException();
            if (c == '\\') {
                if (position >= input.length()) throw new IllegalArgumentException();
                c = input.charAt(position++);
                int escape = "\"\\/bfnrt".indexOf(c);
                if (escape >= 0) c = "\"\\/\b\f\n\r\t".charAt(escape);
                else if (c == 'u') {
                    if (position + 4 > input.length()) throw new IllegalArgumentException();
                    int code = 0;
                    for (int i = 0; i < 4; i++) {
                        char hex = input.charAt(position++);
                        int digit = "0123456789abcdef".indexOf(Character.toLowerCase(hex));
                        if (digit < 0) throw new IllegalArgumentException();
                        code = code * 16 + digit;
                    }
                    c = (char) code;
                } else throw new IllegalArgumentException();
            }
            result.append(c);
        }
        throw new IllegalArgumentException();
    }
}
