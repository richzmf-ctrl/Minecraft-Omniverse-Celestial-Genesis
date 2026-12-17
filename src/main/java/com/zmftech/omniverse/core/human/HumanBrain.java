package com.zmftech.omniverse.core.human;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.zmftech.omniverse.core.util.Json;

/**
 * Conversation engine. Uses ONE shared local language model through an OpenAI-compatible endpoint served on
 * this computer (e.g. llama.cpp's llama-server with a small GGUF model; default http://127.0.0.1:8080).
 * Requests run on a single background thread, never on the game tick. If no local model is running, replies
 * come from a small rule-based fallback and are clearly marked "[offline dialogue]" — never passed off as AI.
 */
public final class HumanBrain {
	public record Reply(String text, boolean fromModel) {
	}

	private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(3)).build();
	private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "ZMF-LivingHumanDNA");
		t.setDaemon(true);
		return t;
	});
	public volatile String endpoint = "http://127.0.0.1:8080/v1/chat/completions";
	public volatile String model = "local";
	public volatile int maxTokens = 120;
	public volatile boolean modelOnline = false;
	/** Measured local-model latency (ms) of the last successful reply and running average; 0 = none yet. */
	public volatile long lastMillis, avgMillis, replies;
	/** Extra true context for a character (store stock for employees etc.), supplied by the game. */
	public static volatile java.util.function.Function<HumanRecord, String> extraContext = h -> "";

	private static final Pattern NAME = Pattern.compile("(?i)\\b(?:my name is|i am|i'm|call me)\\s+([A-Z][a-zA-Z'-]{1,20})");

	public static String systemPrompt(HumanRecord h, String place, String time, String weather, String speaker) {
		StringBuilder b = new StringBuilder();
		b.append("You are ").append(h.name()).append(", a fictional person in a Minecraft-style simulation of Earth (you are not a real person). ");
		b.append("Age ").append(h.age).append(". Occupation: ").append(h.occupation).append(". Personality: ").append(h.personality).append(". ");
		if (!h.interests.isBlank()) b.append("Interests: ").append(h.interests).append(". ");
		if (!h.biography.isBlank()) b.append("Biography: ").append(h.biography).append(" ");
		b.append("Your relationship with ").append(speaker).append(": ").append(h.relationship).append(". ");
		b.append("You are at ").append(place).append(". Local in-game time: ").append(time).append(". Weather: ").append(weather).append(". ");
		if (!h.memories.isEmpty()) {
			b.append("Things you remember: ");
			int from = Math.max(0, h.memories.size() - 12);
			for (int i = from; i < h.memories.size(); i++) b.append(h.memories.get(i)).append("; ");
		}
		if (!h.traits.isEmpty()) b.append("You look like: ").append(Appearance.describe(h)).append(". ");
		if (!h.trait("inspiredBy", "").isBlank()) b.append("You are a fictional character inspired by ").append(h.trait("inspiredBy", "")).append(", not that real person. ");
		String extra = extraContext.apply(h);
		if (extra != null && !extra.isBlank()) b.append(extra).append(' ');
		b.append("Magic and witchcraft in this world are fictional game mechanics: if they come up, separate in-game effects from real history and folklore, ")
				.append("and never claim real spirit contact, real predictions or real magical results. ");
		b.append("Reply in character in 1-3 short spoken sentences. Never claim real-world facts about real people as certain.");
		return b.toString();
	}

	public CompletableFuture<Reply> reply(HumanRecord h, String speaker, String message, String place, String time, String weather) {
		return CompletableFuture.supplyAsync(() -> {
			long t0 = System.nanoTime();
			try {
				List<Object> msgs = new ArrayList<>();
				msgs.add(Map.of("role", "system", "content", systemPrompt(h, place, time, weather, speaker)));
				int from = Math.max(0, h.history.size() - 8);
				for (int i = from; i < h.history.size(); i++) {
					String line = h.history.get(i);
					boolean mine = line.startsWith(h.first + ":");
					msgs.add(Map.of("role", mine ? "assistant" : "user", "content", line.substring(line.indexOf(':') + 1).trim()));
				}
				msgs.add(Map.of("role", "user", "content", speaker + " says: " + message));
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("model", model);
				body.put("messages", msgs);
				body.put("max_tokens", maxTokens);
				body.put("temperature", 0.8);
				HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(90))
						.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build();
				HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
				if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
				Map<String, Object> root = Json.obj(Json.parse(resp.body()));
				Map<String, Object> choice = Json.obj(Json.arr(root.get("choices")).get(0));
				String text = Json.str(Json.obj(choice.get("message")).get("content"), "").trim();
				text = text.replaceAll("(?s)<think>.*?</think>", "").trim();
				if (text.isEmpty()) throw new IllegalStateException("empty reply");
				modelOnline = true;
				long ms = (System.nanoTime() - t0) / 1_000_000;
				lastMillis = ms;
				replies++;
				avgMillis = avgMillis == 0 ? ms : (avgMillis * 4 + ms) / 5;
				return new Reply(text, true);
			} catch (Exception e) {
				modelOnline = false;
				return new Reply(fallback(h, speaker, message), false);
			}
		}, worker);
	}

	/** Rule-based offline dialogue. Deterministic, honest, and always labelled as such by the caller. */
	public static String fallback(HumanRecord h, String speaker, String message) {
		String m = message.toLowerCase();
		Random r = new Random(message.hashCode() * 31L + h.id.hashCode());
		if (m.matches(".*\\b(hi|hello|hey|yo|good (morning|evening|afternoon))\\b.*"))
			return pick(r, "Hi " + speaker + "! I'm " + h.first + ".", "Hey there, " + speaker + ".", "Hello! Nice to see you, " + speaker + ".");
		if (m.contains("your name") || m.contains("who are you")) return "I'm " + h.name() + ". I work as a " + h.occupation + ".";
		if (m.contains("how are you")) return pick(r, "Doing alright, thanks for asking.", "Pretty good! Busy day.", "Can't complain.");
		if (m.contains("what do you do") || m.contains("job") || m.contains("work")) return "I'm a " + h.occupation + ". It keeps me busy.";
		if (m.contains("like") || m.contains("hobby") || m.contains("fun")) return "I'm really into " + h.interests + ".";
		if (m.contains("remember")) return h.memories.isEmpty() ? "I don't think we've met before." : "I remember: " + h.memories.get(h.memories.size() - 1);
		String extra = extraContext.apply(h);
		if (extra != null && extra.contains("ONLY items in stock") && (m.contains("have") || m.contains("sell") || m.contains("price") || m.contains("stock") || m.contains("buy") || m.contains("seed"))) {
			String list = extra.substring(extra.indexOf("are: ") + 5);
			int cut = list.indexOf(". If asked");
			list = cut > 0 ? list.substring(0, cut) : list;
			if (list.length() > 220) list = list.substring(0, 217) + "...";
			return "Here's what we have right now: " + list + ". Use the store screen to buy.";
		}
		if (m.contains("bye") || m.contains("see you")) return pick(r, "See you around, " + speaker + "!", "Take care!");
		return pick(r, "Interesting. Tell me more.", "Hmm, I'm not sure what you mean.", "Ha, okay " + speaker + ".");
	}

	private static String pick(Random r, String... s) {
		return s[r.nextInt(s.length)];
	}

	/** Updates memories/relationship after an exchange (separate per character). */
	public static void learn(HumanRecord h, String speaker, String message, String reply, String place) {
		Matcher mm = NAME.matcher(message);
		if (mm.find()) h.remember("The player introduced themselves as " + mm.group(1));
		boolean firstMeeting = h.history.stream().noneMatch(l -> l.startsWith(speaker + ":"));
		if (firstMeeting) h.remember("Met " + speaker + " at " + place);
		h.addHistory(speaker + ": " + message);
		h.addHistory(h.first + ": " + reply);
		h.bump(message.length() > 3 ? 1 : 0);
	}

	public void shutdown() {
		worker.shutdownNow();
	}
}
