package io.xtm.cs16.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small strict JSON reader/writer with size and depth limits (imports are untrusted). */
public final class Json {
    private static final int MAX_LEN = 512 * 1024;
    private static final int MAX_DEPTH = 16;
    private final String s;
    private int p;

    private Json(String s) { this.s = s; }

    public static Object parse(String text) {
        if (text == null || text.length() > MAX_LEN) throw bad("file too large or empty");
        Json j = new Json(text);
        Object v = j.value(0);
        j.ws();
        if (j.p != j.s.length()) throw bad("trailing data");
        return v;
    }

    private static IllegalArgumentException bad(String m) { return new IllegalArgumentException("Invalid JSON: " + m); }

    private void ws() { while (p < s.length() && " \t\r\n﻿".indexOf(s.charAt(p)) >= 0) p++; }

    private char next() {
        if (p >= s.length()) throw bad("unexpected end");
        return s.charAt(p++);
    }

    private Object value(int depth) {
        if (depth > MAX_DEPTH) throw bad("nested too deeply");
        ws();
        char c = next();
        if (c == '{') {
            Map<String, Object> m = new LinkedHashMap<>();
            ws();
            if (p < s.length() && s.charAt(p) == '}') { p++; return m; }
            while (true) {
                ws();
                if (next() != '"') throw bad("key expected");
                String k = string();
                ws();
                if (next() != ':') throw bad("':' expected");
                m.put(k, value(depth + 1));
                ws();
                char d = next();
                if (d == '}') return m;
                if (d != ',') throw bad("',' expected");
            }
        }
        if (c == '[') {
            List<Object> l = new ArrayList<>();
            ws();
            if (p < s.length() && s.charAt(p) == ']') { p++; return l; }
            while (true) {
                l.add(value(depth + 1));
                ws();
                char d = next();
                if (d == ']') return l;
                if (d != ',') throw bad("',' expected");
            }
        }
        if (c == '"') return string();
        p--;
        if (s.startsWith("true", p)) { p += 4; return Boolean.TRUE; }
        if (s.startsWith("false", p)) { p += 5; return Boolean.FALSE; }
        if (s.startsWith("null", p)) { p += 4; return null; }
        int start = p;
        while (p < s.length() && "+-0123456789.eE".indexOf(s.charAt(p)) >= 0) p++;
        try {
            double d = Double.parseDouble(s.substring(start, p));
            if (Double.isNaN(d) || Double.isInfinite(d)) throw bad("number out of range");
            return d;
        } catch (NumberFormatException e) {
            throw bad("unexpected token");
        }
    }

    private String string() {
        StringBuilder b = new StringBuilder();
        while (true) {
            char c = next();
            if (c == '"') return b.toString();
            if (c != '\\') { b.append(c); continue; }
            char e = next();
            switch (e) {
                case 'n': b.append('\n'); break;
                case 't': b.append('\t'); break;
                case 'r': b.append('\r'); break;
                case 'b': b.append('\b'); break;
                case 'f': b.append('\f'); break;
                case 'u':
                    if (p + 4 > s.length()) throw bad("bad escape");
                    try { b.append((char) Integer.parseInt(s.substring(p, p + 4), 16)); }
                    catch (NumberFormatException x) { throw bad("bad escape"); }
                    p += 4;
                    break;
                case '"': case '\\': case '/': b.append(e); break;
                default: throw bad("bad escape");
            }
        }
    }

    public static String write(Object v) {
        StringBuilder b = new StringBuilder();
        write(b, v);
        return b.toString();
    }

    private static void write(StringBuilder b, Object v) {
        if (v == null) b.append("null");
        else if (v instanceof Map) {
            b.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!first) b.append(',');
                first = false;
                write(b, e.getKey().toString());
                b.append(':');
                write(b, e.getValue());
            }
            b.append('}');
        } else if (v instanceof List) {
            b.append('[');
            boolean first = true;
            for (Object o : (List<?>) v) {
                if (!first) b.append(',');
                first = false;
                write(b, o);
            }
            b.append(']');
        } else if (v instanceof String) {
            b.append('"');
            for (char c : ((String) v).toCharArray()) {
                if (c == '"' || c == '\\') b.append('\\').append(c);
                else if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                else b.append(c);
            }
            b.append('"');
        } else if (v instanceof Float || v instanceof Double) {
            double d = ((Number) v).doubleValue();
            b.append(Math.round(d * 10000.0) / 10000.0);
        } else b.append(v);
    }
}
