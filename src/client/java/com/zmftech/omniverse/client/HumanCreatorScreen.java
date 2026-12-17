package com.zmftech.omniverse.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.zmftech.omniverse.core.human.Appearance;
import com.zmftech.omniverse.core.human.HumanRecord;
import com.zmftech.omniverse.core.human.NameBank;
import com.zmftech.omniverse.core.human.VoiceProfile;
import com.zmftech.omniverse.core.util.Json;
import com.zmftech.omniverse.mc.HumanService;
import com.zmftech.omniverse.mc.SkinPack;

/**
 * ZMF HumanCreator V2. Three pages: Identity, Appearance, Voice and Templates. Text comes from the clipboard
 * (copy, then press Paste). Characters are fictional AI simulations; real people only with their permission.
 */
public class HumanCreatorScreen extends OmniScreen {
	private HumanRecord h = NameBank.stranger(new Random(), 43.2, -77.2);
	private int tab;
	private boolean generatedSkin = true;
	private static final String[] GENDERS = {"woman", "man", "non-binary", "unspecified"};
	private static final String[] RELS = {"stranger", "acquaintance", "friend", "close friend", "family"};
	private static final String[] KINDS = {"original character", "fictional version of myself", "fictional version of a friend", "fictional version of family",
			"celebrity-inspired character", "movie/TV-inspired character", "random stranger"};
	private int kind;

	public HumanCreatorScreen() {
		super("ZMF HUMANCREATOR V2  -  fictional AI simulation");
		h.origin = "created";
		h.biography = "";
	}

	static Path templates() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("zmf_omniverse").resolve("templates");
	}

	static int idx(String[] a, String v) {
		for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i;
		return -1;
	}

	static String cyc(String[] a, String v) {
		return a[(idx(a, v) + 1) % a.length];
	}

	static String cyc(String[][] a, String v) {
		int i = 0;
		for (; i < a.length; i++) if (a[i][0].equals(v)) break;
		return a[(i + 1) % a.length][0];
	}

	void trait(String k, String v) {
		h.traits.put(k, v);
	}

	@Override
	protected void init() {
		String[] tabs = {"Identity", "Appearance", "Voice + templates"};
		for (int i = 0; i < 3; i++) {
			int k = i;
			var b = btn(tabs[i], 10 + i * 124, 20, 120, () -> {
				tab = k;
				refresh();
			});
			b.active = tab != i;
		}
		int x = 10, y = 46, w = 150;
		if (tab == 0) {
			btn("Kind: next", x, y, w, () -> {
				kind = (kind + 1) % KINDS.length;
				trait("kind", KINDS[kind]);
			});
			btn("Name: paste", x + 154, y, w, () -> paste(40, c -> {
				String[] p = c.split("\\s+", 2);
				h.first = p[0];
				h.last = p.length > 1 ? p[1] : "";
			}));
			y += 22;
			btn("Random name", x, y, w, () -> {
				HumanRecord r = NameBank.stranger(new Random(), 43.2, -77.2);
				h.first = r.first;
				h.last = r.last;
			});
			btn("Inspired by: paste", x + 154, y, w, () -> paste(80, c -> trait("inspiredBy", c)));
			y += 22;
			btn("Age -", x, y, 73, () -> h.age = Math.max(1, h.age - 1));
			btn("Age +", x + 77, y, 73, () -> h.age = Math.min(110, h.age + 1));
			btn("Birthday: paste", x + 154, y, w, () -> paste(20, c -> trait("birthday", c)));
			y += 22;
			btn("Gender", x, y, w, () -> h.gender = cyc(GENDERS, h.gender));
			btn("Personality", x + 154, y, w, () -> h.personality = cyc(NameBank.PERSONALITIES, h.personality));
			y += 22;
			btn("Occupation: next", x, y, w, () -> h.occupation = cyc(NameBank.JOBS, h.occupation));
			btn("Occupation: paste", x + 154, y, w, () -> paste(60, c -> h.occupation = c));
			y += 22;
			btn("Interests: paste", x, y, w, () -> paste(120, c -> h.interests = c));
			btn("Hobbies: paste", x + 154, y, w, () -> paste(120, c -> trait("hobbies", c)));
			y += 22;
			btn("Biography: paste", x, y, w, () -> paste(1200, c -> h.biography = c));
			btn("Relationship", x + 154, y, w, () -> h.relationship = cyc(RELS, h.relationship));
			y += 22;
			btn("Home address: paste", x, y, w, () -> paste(120, c -> trait("homeAddress", c)));
			btn("Coven member: " + ("coven".equals(h.traits.get("role")) ? "yes" : "no"), x + 154, y, w, () -> {
				if ("coven".equals(h.traits.get("role"))) h.traits.remove("role");
				else trait("role", "coven");
				refresh();
			});
		} else if (tab == 1) {
			btn("Skin tone", x, y, w, () -> trait("skinTone", cyc(Appearance.SKIN_TONES, h.trait("skinTone", ""))));
			btn("Hair color", x + 154, y, w, () -> trait("hairColor", cyc(Appearance.HAIR_COLORS, h.trait("hairColor", ""))));
			y += 22;
			btn("Hairstyle", x, y, w, () -> trait("hairstyle", cyc(Appearance.HAIRSTYLES, h.trait("hairstyle", ""))));
			btn("Hair length", x + 154, y, w, () -> trait("hairLength", cyc(Appearance.HAIR_LENGTHS, h.trait("hairLength", ""))));
			y += 22;
			btn("Eye color", x, y, w, () -> trait("eyeColor", cyc(Appearance.EYE_COLORS, h.trait("eyeColor", ""))));
			btn("Face shape", x + 154, y, w, () -> trait("faceShape", cyc(Appearance.FACE_SHAPES, h.trait("faceShape", ""))));
			y += 22;
			btn("Body type", x, y, w, () -> trait("bodyType", cyc(Appearance.BODY_TYPES, h.trait("bodyType", ""))));
			btn("Height -", x + 154, y, 73, () -> trait("heightCm", String.valueOf(Math.max(50, Integer.parseInt(h.trait("heightCm", "170")) - 2))));
			btn("Height +", x + 231, y, 73, () -> trait("heightCm", String.valueOf(Math.min(230, Integer.parseInt(h.trait("heightCm", "170")) + 2))));
			y += 22;
			btn("Clothing", x, y, w, () -> trait("clothing", cyc(Appearance.CLOTHING, h.trait("clothing", ""))));
			btn("Accessories", x + 154, y, w, () -> trait("accessories", cyc(Appearance.ACCESSORIES, h.trait("accessories", "none"))));
			y += 22;
			btn("Skin: " + (generatedSkin ? "generated from traits" : "built-in " + h.skin), x, y, w * 2 + 4, () -> {
				if (generatedSkin) {
					generatedSkin = false;
					h.skin = NameBank.SKINS[0];
				} else if (idx(NameBank.SKINS, h.skin) == NameBank.SKINS.length - 1) generatedSkin = true;
				else h.skin = cyc(NameBank.SKINS, h.skin);
				refresh();
			});
			y += 22;
			btn("Reference photo: paste file path", x, y, w * 2 + 4, () -> paste(400, path -> {
				try {
					var img = javax.imageio.ImageIO.read(Path.of(path.replace("\"", "")).toFile());
					if (img == null) throw new IllegalArgumentException("not an image");
					String[] s = Appearance.suggestFromReference(img);
					trait("hairColor", s[0]);
					trait("skinTone", s[1]);
					status = "Suggested from photo: " + s[0] + " hair, " + s[1] + " skin. (Rough colours only - not a likeness.)";
				} catch (Exception e) {
					status = "Could not read image: " + e.getMessage();
				}
			}));
		} else {
			btn("Voice", x, y, w, () -> h.voice.voice = cyc(VoiceProfile.VOICES, h.voice.voice));
			btn("Tone", x + 154, y, w, () -> h.voice.tone = cyc(VoiceProfile.TONES, h.voice.tone));
			y += 22;
			btn("Pitch -", x, y, 73, () -> h.voice.pitch = Math.max(0.5, Math.round((h.voice.pitch - 0.05) * 100) / 100.0));
			btn("Pitch +", x + 77, y, 73, () -> h.voice.pitch = Math.min(1.5, Math.round((h.voice.pitch + 0.05) * 100) / 100.0));
			btn("Accent", x + 154, y, w, () -> h.voice.accent = cyc(VoiceProfile.ACCENTS, h.voice.accent));
			y += 22;
			btn("Preview voice", x, y, w, () -> VoiceClient.preview(h.voice, h.gender, "Hi, I'm " + h.first + "."));
			btn("Random voice", x + 154, y, w, () -> h.voice = VoiceProfile.random(new Random(), h.gender));
			y += 30;
			btn("Save as template", x, y, w, () -> {
				try {
					Files.createDirectories(templates());
					String file = (h.first + "_" + h.last).replaceAll("[^A-Za-z0-9_-]", "_") + ".json";
					Files.writeString(templates().resolve(file), Json.write(h.toTemplate()), StandardCharsets.UTF_8);
					status = "Saved template " + file + " (config/zmf_omniverse/templates).";
				} catch (Exception e) {
					status = "Save failed: " + e.getMessage();
				}
			});
			btn("Load next template", x + 154, y, w, this::loadNextTemplate);
			y += 22;
			btn("Duplicate (new identity)", x, y, w, () -> {
				h = h.duplicate();
				status = "Duplicate made: same look and voice, a new person with no memories.";
			});
			btn("Create a household of 3", x + 154, y, w, () -> {
				Srv.run(p -> HumanService.household(p, 3));
				onClose();
			});
		}
		btn("CREATE HUMAN", this.width / 2 - 100, this.height - 50, 200, this::create);
		closeButton();
	}

	private int templateIndex;

	void loadNextTemplate() {
		try {
			List<Path> files = new ArrayList<>();
			if (Files.isDirectory(templates())) try (var s = Files.list(templates())) {
				s.filter(f -> f.toString().endsWith(".json")).sorted().forEach(files::add);
			}
			if (files.isEmpty()) {
				status = "No templates yet. Save one first.";
				return;
			}
			Path f = files.get(templateIndex++ % files.size());
			h = HumanRecord.fromTemplate(Json.obj(Json.parse(Files.readString(f, StandardCharsets.UTF_8))));
			status = "Loaded template " + f.getFileName() + " (new identity).";
		} catch (Exception e) {
			status = "Could not load template: " + e.getMessage();
		}
	}

	private void create() {
		if (!Srv.available()) {
			status = "HumanCreator needs a singleplayer world in v0.1.2.";
			return;
		}
		if (h.relationship.equals("family")) h.friendship = 50;
		if (h.biography.isBlank()) h.biography = "A fictional " + h.age + "-year-old " + h.occupation + ".";
		if (!h.trait("inspiredBy", "").isBlank()) h.biography += " (Fictional AI simulation inspired by " + h.trait("inspiredBy", "") + "; not the real person.)";
		HumanRecord made = h;
		boolean gen = generatedSkin;
		Srv.run(p -> {
			if (gen) try {
				SkinPack.write(made);
			} catch (Exception e) {
				p.sendSystemMessage(net.minecraft.network.chat.Component.literal("[HumanCreator] Skin could not be generated (" + e.getMessage() + "); using a built-in skin."));
			}
			HumanService.create(p, made);
		});
		onClose();
	}

	@Override
	protected void body(GuiGraphicsExtractor g) {
		int x = Math.max(330, this.width / 2 + 20), y = 46;
		String[] lines = {"Name: " + h.name() + "   (" + h.trait("kind", "original character") + ")", "Age " + h.age + ", born " + h.trait("birthday", "?") + ", " + h.gender,
				"Personality: " + h.personality, "Occupation: " + h.occupation, "Interests: " + h.interests + "  Hobbies: " + h.trait("hobbies", "-"),
				"Relationship: " + h.relationship, "Looks: " + Appearance.describe(h), "Voice: " + h.voice.voice + ", " + h.voice.tone + ", pitch " + h.voice.pitch + ", " + h.voice.accent,
				"Inspired by: " + h.trait("inspiredBy", "(nobody - original)"), "Biography: " + (h.biography.isBlank() ? "(paste one)" : h.biography)};
		for (String l : lines) {
			line(g, l, x, y, 0xffe0e0e0);
			y += 12;
		}
		g.text(this.font, "Real people: only with their permission. Every character is labelled a fictional simulation.", 10, this.height - 64, 0xff909090);
	}
}
