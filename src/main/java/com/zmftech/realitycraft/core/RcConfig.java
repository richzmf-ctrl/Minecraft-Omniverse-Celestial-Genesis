package com.zmftech.realitycraft.core;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.TreeMap;

/** Base for the flat key=value config files. Unknown keys are ignored and bad values fall back to defaults. */
public abstract class RcConfig {
	protected void validate() {
	}

	public void load(Path file) {
		if (Files.exists(file)) {
			Properties p = new Properties();
			try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				p.load(r);
			} catch (IOException | IllegalArgumentException e) {
				p.clear();
			}
			for (Field f : fields()) {
				String v = p.getProperty(f.getName());
				if (v != null) set(f, v.trim());
			}
		}
		validate();
	}

	public void save(Path file) throws IOException {
		validate();
		Files.createDirectories(file.toAbsolutePath().getParent());
		TreeMap<String, String> m = new TreeMap<>();
		try {
			for (Field f : fields()) m.put(f.getName(), String.valueOf(f.get(this)));
		} catch (IllegalAccessException e) {
			throw new IOException(e);
		}
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
			w.write("# RealityCraft settings\n");
			for (var e : m.entrySet()) w.write(e.getKey() + "=" + e.getValue().replace("\\", "\\\\") + "\n");
		}
		Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
	}

	private java.util.List<Field> fields() {
		java.util.List<Field> l = new java.util.ArrayList<>();
		for (Field f : getClass().getFields()) if (!Modifier.isStatic(f.getModifiers()) && !Modifier.isFinal(f.getModifiers())) l.add(f);
		return l;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void set(Field f, String v) {
		try {
			Class<?> t = f.getType();
			if (t == boolean.class) {
				if (v.equals("true") || v.equals("false")) f.setBoolean(this, v.equals("true"));
			} else if (t == int.class) f.setInt(this, Integer.parseInt(v));
			else if (t == float.class) {
				float x = Float.parseFloat(v);
				if (Float.isFinite(x)) f.setFloat(this, x);
			} else if (t == String.class) f.set(this, v);
			else if (t.isEnum()) f.set(this, Enum.valueOf((Class<? extends Enum>) t, v));
		} catch (IllegalArgumentException | IllegalAccessException ignored) {
			// keep the default
		}
	}
}
