package com.zmftech.omniverse.client;

import java.util.UUID;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.zmftech.omniverse.core.human.HumanRecord;
import com.zmftech.omniverse.core.human.VoiceProfile;
import com.zmftech.omniverse.mc.HumanService;

/** VoiceDNA Editor for one AI human (the nearest one, or the one opened from the Identity Viewer). */
final class VoiceEditorScreen extends OmniScreen {
	private HumanRecord h;
	private final UUID target;

	VoiceEditorScreen(UUID target) {
		super("VOICEDNA EDITOR  -  synthetic voices");
		this.target = target;
		Srv.call(p -> {
			if (target != null) return HumanService.store().get(target);
			HumanRecord best = null;
			double bd = 1e9;
			for (UUID id : HumanService.activeIds()) {
				var e = p.level().getEntity(id);
				HumanRecord r = HumanService.store().get(id);
				if (e != null && r != null && e.distanceToSqr(p) < bd) {
					bd = e.distanceToSqr(p);
					best = r;
				}
			}
			return bd < 100 ? best : null;
		}, r -> {
			h = r;
			status = r == null ? "Stand within 10 blocks of an AI human, then open the editor." : "";
			refresh();
		});
	}

	@Override
	protected void init() {
		if (h == null) {
			closeButton();
			return;
		}
		VoiceProfile v = h.voice;
		int x = 10, y = 90, w = 120;
		btn("Voice", x, y, w, () -> v.voice = VoiceProfile.VOICES[(java.util.Arrays.asList(VoiceProfile.VOICES).indexOf(v.voice) + 1) % VoiceProfile.VOICES.length]);
		btn("Tone", x + 124, y, w, () -> v.tone = VoiceProfile.TONES[(java.util.Arrays.asList(VoiceProfile.TONES).indexOf(v.tone) + 1) % VoiceProfile.TONES.length]);
		btn("Accent", x + 248, y, w, () -> v.accent = VoiceProfile.ACCENTS[(java.util.Arrays.asList(VoiceProfile.ACCENTS).indexOf(v.accent) + 1) % VoiceProfile.ACCENTS.length]);
		y += 22;
		btn("Pitch -", x, y, 58, () -> v.pitch = Math.max(0.5, Math.round((v.pitch - 0.05) * 100) / 100.0));
		btn("Pitch +", x + 62, y, 58, () -> v.pitch = Math.min(1.5, Math.round((v.pitch + 0.05) * 100) / 100.0));
		btn("Speed -", x + 124, y, 58, () -> v.rate = Math.max(-5, v.rate - 1));
		btn("Speed +", x + 186, y, 58, () -> v.rate = Math.min(5, v.rate + 1));
		btn("Volume -", x + 248, y, 58, () -> v.volume = Math.max(0, v.volume - 10));
		btn("Volume +", x + 310, y, 58, () -> v.volume = Math.min(100, v.volume + 10));
		y += 22;
		btn("Pronunciation: paste word=say", x, y, 200, () -> paste(80, t -> {
			int i = t.indexOf('=');
			if (i > 0) v.pronunciations.put(t.substring(0, i).trim(), t.substring(i + 1).trim());
			else status = "Copy text like: Froelicher=Frail-icker";
		}));
		btn("Clear pronunciations", x + 204, y, 140, v.pronunciations::clear);
		y += 22;
		btn("Voice reference: paste file path", x, y, 200, () -> paste(400, t -> v.referenceFile = t));
		btn("I have permission: " + (v.referencePermission ? "YES" : "no"), x + 204, y, 170, () -> {
			v.referencePermission = !v.referencePermission;
			refresh();
		});
		y += 28;
		btn("Preview", x, y, 100, () -> VoiceClient.preview(v, h.gender, "Hi, I'm " + h.first + ". This is my synthetic voice."));
		btn("Save", x + 104, y, 100, () -> {
			if (!v.referenceFile.isBlank() && !v.referencePermission) {
				status = "Confirm you have permission to use that recording, or clear the path.";
				return;
			}
			Srv.run(p -> HumanService.store().save());
			status = "Saved " + h.first + "'s voice.";
		});
		closeButton();
	}

	@Override
	protected void body(GuiGraphicsExtractor g) {
		if (h == null) return;
		VoiceProfile v = h.voice;
		String[] l = {h.name() + " - " + h.occupation, "Voice: " + v.voice + "   tone: " + v.tone + "   accent: " + v.accent + "   pitch: " + v.pitch + "   speed: " + v.rate + "   volume: " + v.volume,
				"Pronunciations: " + (v.pronunciations.isEmpty() ? "(none)" : v.pronunciations.toString()),
				"Reference recording: " + (v.referenceFile.isBlank() ? "(none)" : v.referenceFile + (v.referencePermission ? " (permission confirmed)" : " (permission NOT confirmed)"))};
		int y = 26;
		for (String s : l) {
			line(g, s, 10, y, 0xffe0e0e0);
			y += 12;
		}
		g.text(this.font, "All voices are synthetic (Windows built-in voices or your local Piper server). Accent uses voices installed on your PC.", 10, this.height - 76, 0xff909090);
		g.text(this.font, "Reference recordings are stored for future local cloning; v0.1.2 does not clone voices automatically.", 10, this.height - 64, 0xff909090);
	}
}
