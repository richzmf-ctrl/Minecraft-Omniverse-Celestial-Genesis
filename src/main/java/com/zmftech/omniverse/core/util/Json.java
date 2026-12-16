package com.zmftech.omniverse.core.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal, dependency-free JSON reader/writer used by the EarthDNA core so the
 * geographic engine can be compiled and unit-tested without Minecraft on the classpath.
 * Objects become {@link LinkedHashMap}, arrays {@link ArrayList}, numbers {@link Double}.
 */
public final class Json {
	private final String s;
	private int i;

	private Json(String s) {
		this.s = s;
	}

	public static Object parse(String text) {
		Json p = new Json(text);
		p.ws();
		Object v = p.value();
		p.ws();
		if (p.i != p.s.length()) throw p.err("trailing characters");
		return v;
	}

	@SuppressWarnings("unchecked")
	public static Map<String, Object> obj(Object o) {
		return o instanceof Map ? (Map<String, Object>) o : null;
	}

	@SuppressWarnings("unchecked")
	public static List<Object> arr(Object o) {
		return o instanceof List ? (List<Object>) o : null;
	}

	public static double num(Object o, double def) {
		return o instanceof Number n ? n.doubleValue() : def;
	}

	public static String str(Object o, String def) {
		return o instanceof String str ? str : def;
	}

	public static boolean bool(Object o, boolean def) {
		return o instanceof Boolean b ? b : def;
	}

	private RuntimeException err(String msg) {
		return new IllegalArgumentException("JSON " + msg + " at " + i);
	}

	private void ws() {
		while (i < s.length()) {
			char c = s.charAt(i);
			if (c == ' ' || c == '\n' || c == '\r' || c == '\t') i++;
			else break;
		}
	}

	private Object value() {
		if (i >= s.length()) throw err("unexpected end");
		char c = s.charAt(i);
		switch (c) {
			case '{': return object();
			case '[': return array();
			case '"': return string();
			case 't': expect("true"); return Boolean.TRUE;
			case 'f': expect("false"); return Boolean.FALSE;
			case 'n': expect("null"); return null;
			default: return number();
		}
	}

	private void expect(String w) {
		if (!s.startsWith(w, i)) throw err("expected " + w);
		i += w.length();
	}

	private Map<String, Object> object() {
		Map<String, Object> m = new LinkedHashMap<>();
		i++;
		ws();
		if (s.charAt(i) == '}') {
			i++;
			return m;
		}
		while (true) {
			ws();
			String k = string();
			ws();
			if (s.charAt(i) != ':') throw err("expected :");
			i++;
			ws();
			m.put(k, value());
			ws();
			char c = s.charAt(i++);
			if (c == '}') return m;
			if (c != ',') throw err("expected , or }");
		}
	}

	private List<Object> array() {
		List<Object> l = new ArrayList<>();
		i++;
		ws();
		if (s.charAt(i) == ']') {
			i++;
			return l;
		}
		while (true) {
			ws();
			l.add(value());
			ws();
			char c = s.charAt(i++);
			if (c == ']') return l;
			if (c != ',') throw err("expected , or ]");
		}
	}

	private String string() {
		if (s.charAt(i) != '"') throw err("expected string");
		i++;
		StringBuilder b = null;
		int start = i;
		while (true) {
			char c = s.charAt(i);
			if (c == '"') {
				String out = b == null ? s.substring(start, i) : b.append(s, start, i).toString();
				i++;
				return out;
			}
			if (c == '\\') {
				if (b == null) b = new StringBuilder();
				b.append(s, start, i);
				char e = s.charAt(i + 1);
				switch (e) {
					case 'n' -> b.append('\n');
					case 't' -> b.append('\t');
					case 'r' -> b.append('\r');
					case 'b' -> b.append('\b');
					case 'f' -> b.append('\f');
					case 'u' -> {
						b.append((char) Integer.parseInt(s.substring(i + 2, i + 6), 16));
						i += 4;
					}
					default -> b.append(e);
				}
				i += 2;
				start = i;
				continue;
			}
			i++;
		}
	}

	private Double number() {
		int start = i;
		while (i < s.length()) {
			char c = s.charAt(i);
			if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') i++;
			else break;
		}
		if (start == i) throw err("unexpected character");
		return Double.parseDouble(s.substring(start, i));
	}

	/** Pretty JSON writer for config, manifests and reports. */
	public static String write(Object o) {
		StringBuilder b = new StringBuilder();
		write(b, o, 0);
		return b.toString();
	}

	private static void write(StringBuilder b, Object o, int ind) {
		if (o == null) b.append("null");
		else if (o instanceof String str) quote(b, str);
		else if (o instanceof Number n) {
			double d = n.doubleValue();
			if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d);
			else b.append(d);
		} else if (o instanceof Boolean) b.append(o);
		else if (o instanceof Map<?, ?> m) {
			b.append("{");
			boolean first = true;
			for (Map.Entry<?, ?> e : m.entrySet()) {
				b.append(first ? "\n" : ",\n");
				first = false;
				b.append("  ".repeat(ind + 1));
				quote(b, String.valueOf(e.getKey()));
				b.append(": ");
				write(b, e.getValue(), ind + 1);
			}
			if (!first) b.append("\n").append("  ".repeat(ind));
			b.append("}");
		} else if (o instanceof List<?> l) {
			b.append("[");
			for (int k = 0; k < l.size(); k++) {
				if (k > 0) b.append(", ");
				write(b, l.get(k), ind + 1);
			}
			b.append("]");
		} else quote(b, o.toString());
	}

	private static void quote(StringBuilder b, String s) {
		b.append('"');
		for (int k = 0; k < s.length(); k++) {
			char c = s.charAt(k);
			switch (c) {
				case '"' -> b.append("\\\"");
				case '\\' -> b.append("\\\\");
				case '\n' -> b.append("\\n");
				case '\r' -> b.append("\\r");
				case '\t' -> b.append("\\t");
				default -> {
					if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
					else b.append(c);
				}
			}
		}
		b.append('"');
	}
}
