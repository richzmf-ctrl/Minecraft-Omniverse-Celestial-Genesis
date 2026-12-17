package com.zmftech.omniverse.client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.TargetDataLine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.human.HumanRecord;
import com.zmftech.omniverse.core.human.VoiceProfile;
import com.zmftech.omniverse.mc.HumanService;
import com.zmftech.omniverse.mc.Omniverse;

/**
 * ZMF ProximityConnect V1 voice + VoiceDNA V1 speech, fully local.
 * <ul>
 * <li>Input: push-to-talk only (hold V, or tap the Proximity Communication Device to start/stop). Audio stays in
 * memory, is written to a temp file only for recognition, and is deleted right after. Never continuous.</li>
 * <li>Speech-to-text: Windows built-in offline recognizer (System.Speech, no download) or a local whisper.cpp server.</li>
 * <li>Text-to-speech: Windows built-in voices (System.Speech) or a local Piper HTTP server. All voices are synthetic.</li>
 * <li>Spatial audio: volume and left/right pan follow the speaking character's position while it plays.</li>
 * </ul>
 * The recognized words are sent as normal chat, so the same nearby-character logic and spell matching apply.
 */
public final class VoiceClient {
	private VoiceClient() {
	}

	private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "ZMF-Voice");
		t.setDaemon(true);
		return t;
	});
	private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(3)).build();
	static final AudioFormat MIC = new AudioFormat(16000f, 16, 1, true, false);
	public static volatile String status = "";
	public static volatile String lastHeard = "";
	private static volatile TargetDataLine line;
	private static volatile ByteArrayOutputStream buf;
	private static volatile long recStart;
	private static boolean keyWasDown;
	private static boolean noticeShown;

	public static boolean windows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	}

	public static boolean recording() {
		return line != null;
	}

	// ------------------------------------------------------------------ input
	public static void toggle() {
		if (recording()) stopAndSend();
		else start();
	}

	public static synchronized void start() {
		if (line != null) return;
		if (Omniverse.config().sttEngine == OmniConfig.SttEngine.OFF) {
			status = "Voice input is off (Local AI Manager).";
			return;
		}
		if (!noticeShown) {
			noticeShown = true;
			ClientMsg.chat("[Voice] Microphone records only while you hold V (or until you tap the device again), max 15 s. Audio is deleted right after it is transcribed on this PC.");
		}
		try {
			TargetDataLine l = AudioSystem.getTargetDataLine(MIC);
			l.open(MIC);
			l.start();
			buf = new ByteArrayOutputStream();
			recStart = System.currentTimeMillis();
			line = l;
			status = "\u25CF Recording... release V to send";
			Thread t = new Thread(() -> {
				byte[] b = new byte[3200];
				while (line == l) {
					int n = l.read(b, 0, b.length);
					if (n > 0) buf.write(b, 0, n);
					if (System.currentTimeMillis() - recStart > 15000) {
						stopAndSend();
						break;
					}
				}
			}, "ZMF-Mic");
			t.setDaemon(true);
			t.start();
		} catch (Exception e) {
			status = "No microphone available: " + e.getMessage();
			line = null;
		}
	}

	public static synchronized void stopAndSend() {
		TargetDataLine l = line;
		if (l == null) return;
		line = null;
		l.stop();
		l.close();
		byte[] pcm = buf.toByteArray();
		buf = null;
		if (pcm.length < 16000) { // < 0.5 s
			status = "Too short - hold V while you speak.";
			return;
		}
		status = "Transcribing on this PC...";
		WORK.submit(() -> {
			String text = transcribe(pcm);
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> {
				if (text == null || text.isBlank()) {
					status = "Didn't catch that.";
					return;
				}
				lastHeard = text.trim();
				status = "Heard: " + lastHeard;
				LocalPlayer p = mc.player;
				if (p != null) p.connection.sendChat(lastHeard.length() > 250 ? lastHeard.substring(0, 250) : lastHeard);
			});
		});
	}

	static String transcribe(byte[] pcm) {
		Path wav = null;
		try {
			wav = Files.createTempFile("zmf_ptt", ".wav");
			try (AudioInputStream in = new AudioInputStream(new ByteArrayInputStream(pcm), MIC, pcm.length / MIC.getFrameSize())) {
				AudioSystem.write(in, AudioFileFormat.Type.WAVE, wav.toFile());
			}
			OmniConfig c = Omniverse.config();
			if (c.sttEngine == OmniConfig.SttEngine.WHISPER_SERVER) return whisper(wav, c.whisperUrl);
			if (!windows()) {
				status = "Built-in speech recognition needs Windows. Choose 'whisper.cpp server' in the Local AI Manager.";
				return null;
			}
			String ps = "Add-Type -AssemblyName System.Speech\n"
					+ "$r = New-Object System.Speech.Recognition.SpeechRecognitionEngine\n"
					+ "$r.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))\n"
					+ "$r.SetInputToWaveFile('" + wav.toAbsolutePath().toString().replace("'", "''") + "')\n"
					+ "$out = @(); while (($x = $r.Recognize()) -ne $null) { $out += $x.Text }\n"
					+ "$r.Dispose(); [Console]::Out.Write(($out -join ' '))\n";
			return powershell(ps, 60);
		} catch (Exception e) {
			status = "Speech recognition failed: " + e.getMessage();
			return null;
		} finally {
			if (wav != null) try {
				Files.deleteIfExists(wav); // never keep microphone audio
			} catch (Exception ignored) {
			}
		}
	}

	static String whisper(Path wav, String url) throws Exception {
		String boundary = "zmf" + System.nanoTime();
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"ptt.wav\"\r\nContent-Type: audio/wav\r\n\r\n";
		body.write(head.getBytes(StandardCharsets.UTF_8));
		body.write(Files.readAllBytes(wav));
		body.write(("\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"response_format\"\r\n\r\njson\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
		HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).header("Content-Type", "multipart/form-data; boundary=" + boundary)
				.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
		if (r.statusCode() != 200) throw new IllegalStateException("whisper HTTP " + r.statusCode());
		var m = com.zmftech.omniverse.core.util.Json.obj(com.zmftech.omniverse.core.util.Json.parse(r.body()));
		return m == null ? null : com.zmftech.omniverse.core.util.Json.str(m.get("text"), "").trim();
	}

	static String powershell(String script, int timeoutSec) throws Exception {
		Path ps1 = Files.createTempFile("zmf_voice", ".ps1");
		try {
			Files.writeString(ps1, "\uFEFF" + script, StandardCharsets.UTF_8);
			Process p = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", ps1.toString()).redirectErrorStream(true).start();
			byte[] out = p.getInputStream().readAllBytes();
			if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) {
				p.destroyForcibly();
				throw new IllegalStateException("PowerShell timed out");
			}
			return new String(out, StandardCharsets.UTF_8);
		} finally {
			Files.deleteIfExists(ps1);
		}
	}

	/** Client tick: hold-V push-to-talk (only when no screen is open). */
	public static void tick(Minecraft mc) {
		boolean down = mc.player != null && mc.gui.screen() == null && keyDown(mc, 86 /* GLFW_KEY_V */);
		if (down && !keyWasDown) start();
		if (!down && keyWasDown && recording()) stopAndSend();
		keyWasDown = down;
	}

	private static java.lang.reflect.Method GLFW_GET_KEY;

	static boolean keyDown(Minecraft mc, int key) {
		try {
			Object w = mc.getWindow();
			long handle = 0;
			for (String m : new String[] {"handle", "getWindow", "window"}) {
				try {
					handle = (long) w.getClass().getMethod(m).invoke(w);
					if (handle != 0) break;
				} catch (NoSuchMethodException ignored) {
				}
			}
			if (handle == 0) return false;
			if (GLFW_GET_KEY == null) GLFW_GET_KEY = Class.forName("org.lwjgl.glfw.GLFW").getMethod("glfwGetKey", long.class, int.class);
			return ((Integer) GLFW_GET_KEY.invoke(null, handle, key)) == 1; // GLFW_PRESS
		} catch (Throwable t) {
			return false;
		}
	}

	// ------------------------------------------------------------------ output
	/** Registered as HumanService.SPEAKER in singleplayer. */
	public static void speak(HumanRecord h, String text, double x, double y, double z) {
		if (Omniverse.config().ttsEngine == OmniConfig.TtsEngine.OFF) return;
		VoiceProfile v = h.voice;
		WORK.submit(() -> {
			try {
				File wav = synthesize(v, h.gender, v.pronounce(text));
				if (wav != null) play(wav, v.volume / 100.0, x, y, z, true);
			} catch (Exception e) {
				status = "Voice output failed: " + e.getMessage();
			}
		});
	}

	public static void preview(VoiceProfile v, String gender, String text) {
		WORK.submit(() -> {
			try {
				File wav = synthesize(v, gender, v.pronounce(text));
				if (wav != null) play(wav, v.volume / 100.0, 0, 0, 0, false);
			} catch (Exception e) {
				status = "Voice preview failed: " + e.getMessage();
			}
		});
	}

	static File synthesize(VoiceProfile v, String gender, String text) throws Exception {
		Path out = Files.createTempFile("zmf_tts", ".wav");
		out.toFile().deleteOnExit();
		OmniConfig c = Omniverse.config();
		if (c.ttsEngine == OmniConfig.TtsEngine.PIPER_HTTP) {
			HttpResponse<byte[]> r = HTTP.send(HttpRequest.newBuilder(URI.create(c.piperUrl)).timeout(Duration.ofSeconds(60)).header("Content-Type", "text/plain; charset=utf-8")
					.POST(HttpRequest.BodyPublishers.ofString(text)).build(), HttpResponse.BodyHandlers.ofByteArray());
			if (r.statusCode() != 200) throw new IllegalStateException("Piper HTTP " + r.statusCode());
			Files.write(out, r.body());
			return out.toFile();
		}
		if (!windows()) {
			status = "Built-in voices need Windows. Choose 'Piper (local server)' in the Local AI Manager.";
			return null;
		}
		Path txt = Files.createTempFile("zmf_tts", ".txt");
		try {
			Files.writeString(txt, text, StandardCharsets.UTF_8);
			String g = v.voice.equals("auto-female") ? "Female" : v.voice.equals("auto-male") ? "Male" : gender.equals("woman") ? "Female" : gender.equals("man") ? "Male" : "NotSet";
			String culture = v.accent.equals("default") ? "" : v.accent;
			int idx = v.voice.startsWith("voice-") ? Integer.parseInt(v.voice.substring(6)) - 1 : -1;
			int pp = v.pitchPercent();
			String ps = "Add-Type -AssemblyName System.Speech\n"
					+ "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer\n"
					+ "$vs = @($s.GetInstalledVoices() | Where-Object { $_.Enabled })\n"
					+ (idx >= 0 ? "if ($vs.Count -gt 0) { $s.SelectVoice($vs[" + idx + " % $vs.Count].VoiceInfo.Name) }\n"
							: "try { $s.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::" + g + ", [System.Speech.Synthesis.VoiceAge]::Adult, 0"
									+ (culture.isEmpty() ? "" : ", [System.Globalization.CultureInfo]'" + culture + "'") + ") } catch {}\n")
					+ "$s.Rate = " + v.effectiveRate() + "\n$s.Volume = 100\n"
					+ "$t = [System.Security.SecurityElement]::Escape((Get-Content -Raw -Encoding UTF8 '" + txt.toString().replace("'", "''") + "'))\n"
					+ "$s.SetOutputToWaveFile('" + out.toString().replace("'", "''") + "')\n"
					+ "$s.SpeakSsml('<speak version=\"1.0\" xmlns=\"http://www.w3.org/2001/10/synthesis\" xml:lang=\"en-US\"><prosody pitch=\"" + (pp >= 0 ? "+" : "") + pp + "%\">' + $t + '</prosody></speak>')\n"
					+ "$s.Dispose()\n";
			powershell(ps, 60);
		} finally {
			Files.deleteIfExists(txt);
		}
		return Files.size(out) > 100 ? out.toFile() : null;
	}

	static void play(File wav, double volume, double x, double y, double z, boolean spatial) throws Exception {
		try (AudioInputStream in = AudioSystem.getAudioInputStream(wav)) {
			Clip clip = AudioSystem.getClip();
			clip.open(in);
			FloatControl gain = clip.isControlSupported(FloatControl.Type.MASTER_GAIN) ? (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN) : null;
			FloatControl pan = clip.isControlSupported(FloatControl.Type.PAN) ? (FloatControl) clip.getControl(FloatControl.Type.PAN) : null;
			Runnable update = () -> {
				double att = 1, p = 0;
				LocalPlayer pl = Minecraft.getInstance().player;
				if (spatial && pl != null) {
					double dx = x - pl.getX(), dz = z - pl.getZ(), d = Math.sqrt(dx * dx + dz * dz + (y - pl.getEyeY()) * (y - pl.getEyeY()));
					double range = Math.max(4, Omniverse.config().talkRange) + 8;
					att = Math.max(0.03, 1 - d / range);
					double yaw = Math.toRadians(pl.getYRot());
					// player's right vector in Minecraft coords is (-cos yaw, -sin yaw)
					double right = (-Math.cos(yaw)) * dx + (-Math.sin(yaw)) * dz;
					p = d < 0.5 ? 0 : Math.max(-1, Math.min(1, right / Math.max(1, d)));
				}
				if (gain != null) gain.setValue((float) Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), 20 * Math.log10(Math.max(1e-4, volume * att)))));
				if (pan != null) pan.setValue((float) p);
			};
			update.run();
			clip.start();
			while (clip.isRunning() || clip.getFramePosition() == 0) {
				Thread.sleep(100);
				update.run();
				if (clip.getFramePosition() >= clip.getFrameLength()) break;
			}
			clip.close();
		} finally {
			wav.delete();
		}
	}
}
