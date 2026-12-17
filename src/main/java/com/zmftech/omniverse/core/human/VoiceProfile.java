package com.zmftech.omniverse.core.human;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import com.zmftech.omniverse.core.util.Json;

/** ZMF VoiceDNA V1: an individual synthetic voice for one AI human. All generated voices are synthetic. */
public final class VoiceProfile {
	public static final String[] TONES = {"neutral", "cheerful", "calm", "serious", "excited", "soft"};
	public static final String[] ACCENTS = {"default", "en-US", "en-GB", "en-AU", "en-IN", "en-CA"};
	public static final String[] VOICES = {"auto-female", "auto-male", "auto-neutral", "voice-1", "voice-2", "voice-3"};

	public String voice = "auto-neutral";
	/** 0.5 .. 1.5 (1 = default). */
	public double pitch = 1.0;
	/** -5 .. +5 speaking speed. */
	public int rate = 0;
	/** 0 .. 100. */
	public int volume = 90;
	public String tone = "neutral";
	public String accent = "default";
	/** word -> how to say it, e.g. "Froelicher" -> "Frail-icker". */
	public final Map<String, String> pronunciations = new LinkedHashMap<>();
	/** Optional path to a voice reference recording the player imported, with permission confirmed. */
	public String referenceFile = "";
	public boolean referencePermission = false;

	public static VoiceProfile random(Random r, String gender) {
		VoiceProfile v = new VoiceProfile();
		v.voice = gender.equals("woman") ? "auto-female" : gender.equals("man") ? "auto-male" : VOICES[r.nextInt(3)];
		v.pitch = Math.round((0.8 + r.nextDouble() * 0.4) * 100) / 100.0;
		v.rate = r.nextInt(5) - 2;
		v.tone = TONES[r.nextInt(TONES.length)];
		return v;
	}

	/** Applies the pronunciation dictionary (whole words, case-insensitive). */
	public String pronounce(String text) {
		String t = text;
		for (Map.Entry<String, String> e : pronunciations.entrySet())
			t = t.replaceAll("(?i)\\b" + java.util.regex.Pattern.quote(e.getKey()) + "\\b", java.util.regex.Matcher.quoteReplacement(e.getValue()));
		return t;
	}

	/** SSML-style prosody: pitch percent offset and rate adjusted by tone. */
	public int pitchPercent() {
		int t = switch (tone) {
			case "cheerful", "excited" -> 8;
			case "serious" -> -6;
			case "soft", "calm" -> -2;
			default -> 0;
		};
		return (int) Math.round((pitch - 1.0) * 100) + t;
	}

	public int effectiveRate() {
		int t = switch (tone) {
			case "excited" -> 2;
			case "calm", "soft" -> -1;
			default -> 0;
		};
		return Math.max(-10, Math.min(10, rate + t));
	}

	public Map<String, Object> toMap() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("voice", voice);
		m.put("pitch", pitch);
		m.put("rate", rate);
		m.put("volume", volume);
		m.put("tone", tone);
		m.put("accent", accent);
		m.put("pronunciations", new LinkedHashMap<String, Object>(pronunciations));
		m.put("referenceFile", referenceFile);
		m.put("referencePermission", referencePermission);
		return m;
	}

	public static VoiceProfile fromMap(Map<String, Object> m) {
		VoiceProfile v = new VoiceProfile();
		if (m == null) return v;
		v.voice = Json.str(m.get("voice"), v.voice);
		v.pitch = Math.max(0.5, Math.min(1.5, Json.num(m.get("pitch"), 1)));
		v.rate = Math.max(-5, Math.min(5, (int) Json.num(m.get("rate"), 0)));
		v.volume = Math.max(0, Math.min(100, (int) Json.num(m.get("volume"), 90)));
		v.tone = Json.str(m.get("tone"), "neutral");
		v.accent = Json.str(m.get("accent"), "default");
		Map<String, Object> p = Json.obj(m.get("pronunciations"));
		if (p != null) p.forEach((k, x) -> v.pronunciations.put(k, String.valueOf(x)));
		v.referenceFile = Json.str(m.get("referenceFile"), "");
		v.referencePermission = Json.bool(m.get("referencePermission"), false);
		return v;
	}
}
