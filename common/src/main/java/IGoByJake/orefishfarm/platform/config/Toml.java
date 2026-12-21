package IGoByJake.orefishfarm.platform.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The part of TOML a settings file needs: [section] headers, key = value lines, # comments, and values that are
 * numbers, true/false, "strings" or [lists] of those (a list may run over several lines). Keys come back as
 * "section.key".
 */
final class Toml {
    private Toml() {}

    static Map<String, Object> parse(String text) {
        Map<String, Object> out = new LinkedHashMap<>();
        String section = "";
        String[] lines = text.split("\r?\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = stripComment(lines[i]).trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("[") && !line.contains("=")) {
                section = line.substring(1, line.lastIndexOf(']')).trim();
                continue;
            }
            int eq = line.indexOf('=');
            if (eq < 0) throw new IllegalArgumentException("line " + (i + 1) + ": no '='");
            String key = unquote(line.substring(0, eq).trim());
            StringBuilder value = new StringBuilder(line.substring(eq + 1).trim());
            while (depth(value) > 0 && i + 1 < lines.length) value.append(' ').append(stripComment(lines[++i]).trim());
            Pos p = new Pos(value.toString());
            Object v = value(p);
            out.put(section.isEmpty() ? key : section + "." + key, v);
        }
        return out;
    }

    private static final class Pos {
        final String s;
        int i;

        Pos(String s) {
            this.s = s;
        }

        void skip() {
            while (this.i < this.s.length() && Character.isWhitespace(this.s.charAt(this.i))) this.i++;
        }
    }

    private static Object value(Pos p) {
        p.skip();
        if (p.i >= p.s.length()) throw new IllegalArgumentException("missing value");
        char c = p.s.charAt(p.i);
        if (c == '[') {
            p.i++;
            List<Object> list = new ArrayList<>();
            while (true) {
                p.skip();
                if (p.i < p.s.length() && p.s.charAt(p.i) == ']') {
                    p.i++;
                    return list;
                }
                list.add(value(p));
                p.skip();
                if (p.i < p.s.length() && p.s.charAt(p.i) == ',') p.i++;
                else if (p.i < p.s.length() && p.s.charAt(p.i) == ']') {
                    p.i++;
                    return list;
                } else throw new IllegalArgumentException("bad list");
            }
        }
        if (c == '"' || c == '\'') {
            StringBuilder sb = new StringBuilder();
            p.i++;
            while (p.i < p.s.length() && p.s.charAt(p.i) != c) {
                char ch = p.s.charAt(p.i++);
                if (ch == '\\' && c == '"' && p.i < p.s.length()) {
                    char e = p.s.charAt(p.i++);
                    sb.append(switch (e) {
                        case 'n' -> '\n';
                        case 't' -> '\t';
                        default -> e;
                    });
                } else sb.append(ch);
            }
            p.i++;
            return sb.toString();
        }
        int start = p.i;
        while (p.i < p.s.length() && ",]".indexOf(p.s.charAt(p.i)) < 0 && !Character.isWhitespace(p.s.charAt(p.i))) p.i++;
        String word = p.s.substring(start, p.i).replace("_", "");
        if (word.equals("true")) return Boolean.TRUE;
        if (word.equals("false")) return Boolean.FALSE;
        try {
            if (word.matches("[+-]?\\d+")) return Long.parseLong(word);
            return Double.parseDouble(word);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("not a value: " + word);
        }
    }

    /** How many list brackets are still open (outside strings). */
    private static int depth(CharSequence s) {
        int d = 0;
        char quote = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == '\\' && quote == '"') i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') quote = c;
            else if (c == '[') d++;
            else if (c == ']') d--;
        }
        return d;
    }

    private static String stripComment(String line) {
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == '\\' && quote == '"') i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') quote = c;
            else if (c == '#') return line.substring(0, i);
        }
        return line;
    }

    private static String unquote(String key) {
        return key.length() >= 2 && (key.startsWith("\"") && key.endsWith("\"")) ? key.substring(1, key.length() - 1) : key;
    }

    static String format(Object v) {
        if (v instanceof List<?> l) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < l.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(format(l.get(i)));
            }
            return sb.append(']').toString();
        }
        if (v instanceof String s) return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
        if (v instanceof Double d) return d == Math.rint(d) && !Double.isInfinite(d) ? String.valueOf(d) : String.valueOf(d);
        return String.valueOf(v);
    }
}
