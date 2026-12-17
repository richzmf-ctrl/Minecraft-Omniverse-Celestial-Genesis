package com.zmftech.omniverse.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.mc.HumanService;
import com.zmftech.omniverse.mc.Omniverse;

/** Local AI Manager + Communication Device: local model endpoint, connection test, talk range, population. */
public class AiManagerScreen extends Screen {
	private String status = "";

	public AiManagerScreen() {
		super(Component.literal("Local AI Manager"));
	}

	@Override
	protected void init() {
		OmniConfig c = Omniverse.config();
		int y = 34;
		String[][] presets = {{"llama.cpp (port 8080)", "http://127.0.0.1:8080/v1/chat/completions"}, {"Ollama (port 11434)", "http://127.0.0.1:11434/v1/chat/completions"},
				{"LM Studio (port 1234)", "http://127.0.0.1:1234/v1/chat/completions"}};
		for (int i = 0; i < presets.length; i++) {
			String[] p = presets[i];
			addRenderableWidget(Button.builder(Component.literal(p[0]), b -> {
				c.aiEndpoint = p[1];
				save();
			}).pos(10 + i * 154, y).size(150, 20).build());
		}
		y += 24;
		addRenderableWidget(Button.builder(Component.literal("Model name: paste"), b -> {
			String s = this.minecraft.keyboardHandler.getClipboard();
			if (s != null && !s.isBlank() && s.length() < 120) {
				c.aiModel = s.trim();
				save();
			}
		}).pos(10, y).size(150, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Test local AI"), b -> test()).pos(164, y).size(150, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Reply length: " + c.aiMaxTokens), b -> {
			c.aiMaxTokens = c.aiMaxTokens >= 300 ? 60 : c.aiMaxTokens + 60;
			save();
			rebuildWidgets();
		}).pos(318, y).size(150, 20).build());
		y += 30;
		int[] ranges = {4, 12, 32};
		String[] names = {"Whisper (4)", "Normal (12)", "Shout (32)"};
		for (int i = 0; i < 3; i++) {
			int r = ranges[i];
			Button b = addRenderableWidget(Button.builder(Component.literal(names[i]), x -> {
				c.talkRange = r;
				save();
				rebuildWidgets();
			}).pos(10 + i * 104, y).size(100, 20).build());
			b.active = c.talkRange != r;
		}
		y += 30;
		for (OmniConfig.PopulationMode m : OmniConfig.PopulationMode.values()) {
			Button b = addRenderableWidget(Button.builder(Component.literal("Population: " + m.name().toLowerCase()), x -> {
				c.populationMode = m;
				save();
				rebuildWidgets();
			}).pos(10 + m.ordinal() * 124, y).size(120, 20).build());
			b.active = c.populationMode != m;
		}
		y += 24;
		addRenderableWidget(Button.builder(Component.literal("Max active humans: " + c.maxActiveHumans), b -> {
			c.maxActiveHumans = c.maxActiveHumans >= 48 ? 4 : c.maxActiveHumans + 4;
			save();
			rebuildWidgets();
		}).pos(10, y).size(200, 20).build());
		y += 24;
		addRenderableWidget(Button.builder(Component.literal("Speech-to-text: " + c.sttEngine.name().toLowerCase().replace('_', ' ')), b -> {
			c.sttEngine = OmniConfig.SttEngine.values()[(c.sttEngine.ordinal() + 1) % OmniConfig.SttEngine.values().length];
			save();
			rebuildWidgets();
		}).pos(10, y).size(200, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Text-to-speech: " + c.ttsEngine.name().toLowerCase().replace('_', ' ')), b -> {
			c.ttsEngine = OmniConfig.TtsEngine.values()[(c.ttsEngine.ordinal() + 1) % OmniConfig.TtsEngine.values().length];
			save();
			rebuildWidgets();
		}).pos(214, y).size(200, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Subtitles: " + (c.subtitles ? "ON" : "OFF")), b -> {
			c.subtitles = !c.subtitles;
			save();
			rebuildWidgets();
		}).pos(418, y).size(100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width / 2 - 40, this.height - 26).size(80, 20).build());
	}

	private void save() {
		Omniverse.saveConfig();
		HumanService.applyConfig();
	}

	private void test() {
		status = "Contacting " + Omniverse.config().aiEndpoint + " ...";
		String body = "{\"model\":\"" + Omniverse.config().aiModel.replace("\"", "") + "\",\"messages\":[{\"role\":\"user\",\"content\":\"Say hello in five words.\"}],\"max_tokens\":20}";
		CompletableFuture.supplyAsync(() -> {
			try {
				HttpClient c = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(3)).build();
				HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create(Omniverse.config().aiEndpoint)).timeout(Duration.ofSeconds(60))
						.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
				return "HTTP " + r.statusCode() + ": " + (r.body().length() > 90 ? r.body().substring(0, 90) + "..." : r.body());
			} catch (Exception e) {
				return "No local AI reachable (" + e.getClass().getSimpleName() + "). Humans use clearly-marked offline dialogue.";
			}
		}).thenAccept(s -> Minecraft.getInstance().execute(() -> status = s));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		OmniConfig c = Omniverse.config();
		g.centeredText(this.font, "LOCAL AI MANAGER  /  COMMUNICATION DEVICE", this.width / 2, 10, 0xffa0ffc0);
		int y = 220;
		String[] lines = {"Endpoint: " + c.aiEndpoint + "   model: " + c.aiModel,
				"Local model status: " + (HumanService.BRAIN.modelOnline ? "ONLINE (last reply came from the model)" : "not confirmed - offline dialogue fallback in use"),
				"Talk: type in normal chat near a human. Say their first name to address one in a group.",
				"Voice: hold V (or tap the Proximity Communication Device) to talk. " + (VoiceClient.windows() ? "Windows built-in speech works offline." : "Not Windows: use whisper.cpp + Piper servers."),
				"whisper.cpp server: " + c.whisperUrl + "   Piper: " + c.piperUrl + "   (paste-free defaults; edit config/zmf_omniverse.json)",
				"Setup: run llama.cpp 'llama-server -m <model>.gguf --port 8080' (or Ollama / LM Studio). No paid APIs, no cloud."};
		for (String l : lines) {
			g.text(this.font, l, 10, y, 0xffe0e0e0);
			y += 12;
		}
		if (!status.isEmpty()) g.centeredText(this.font, status.length() > 140 ? status.substring(0, 140) : status, this.width / 2, this.height - 40, 0xffffcc66);
	}
}
