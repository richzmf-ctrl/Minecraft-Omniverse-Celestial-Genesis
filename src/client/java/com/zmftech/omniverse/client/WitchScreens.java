package com.zmftech.omniverse.client;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.witch.BookOfShadows;
import com.zmftech.omniverse.core.witch.LunarCalendar;
import com.zmftech.omniverse.core.witch.Spell;
import com.zmftech.omniverse.mc.Omniverse;
import com.zmftech.omniverse.mc.WitchcraftService;

/** Book of Shadows, SpellCreator V1 and the Ritual Calendar. All magic is fictional game mechanics. */
final class WitchScreens {
	private WitchScreens() {
	}

	static final String NOTE = "Spells are fictional game mechanics, not real-world magic. Ingredients are in-game items only.";

	static final class Book extends OmniScreen {
		private List<Spell> spells = new ArrayList<>();
		private List<String> journal = List.of(), history = List.of(), herbs = List.of();
		private int page, tab; // 0 spells, 1 journal, 2 history, 3 herbs

		Book() {
			super("BOOK OF SHADOWS");
			load();
		}

		void load() {
			Srv.call(p -> {
				BookOfShadows b = WitchcraftService.book(p.getUUID());
				return new Object[] {new ArrayList<>(b.spells), new ArrayList<>(b.journal), new ArrayList<>(b.history), new ArrayList<>(b.herbs)};
			}, r -> {
				@SuppressWarnings("unchecked")
				List<Spell> s = (List<Spell>) r[0];
				spells = s;
				@SuppressWarnings("unchecked")
				List<String> j = (List<String>) r[1], h = (List<String>) r[2], hb = (List<String>) r[3];
				journal = j;
				history = h;
				herbs = hb;
				refresh();
			});
		}

		@Override
		protected void init() {
			String[] tabs = {"Spells", "Journal", "Casting history", "Herbs discovered"};
			for (int i = 0; i < 4; i++) {
				int k = i;
				var b = btn(tabs[i], 10 + i * 104, 22, 100, () -> {
					tab = k;
					page = 0;
					refresh();
				});
				b.active = tab != i;
			}
			if (tab == 0) {
				int y = 48;
				for (int i = page * 7; i < Math.min(spells.size(), page * 7 + 7); i++) {
					Spell s = spells.get(i);
					btn("Cast", this.width - 186, y - 5, 50, () -> Srv.run(p -> WitchcraftService.begin(p, s)));
					btn("Edit", this.width - 132, y - 5, 50, () -> Minecraft.getInstance().gui.setScreen(new Creator(s)));
					btn("Delete", this.width - 78, y - 5, 56, () -> Srv.run(p -> {
						BookOfShadows bk = WitchcraftService.book(p.getUUID());
						bk.spells.remove(bk.byId(s.id));
						bk.save();
						Minecraft.getInstance().execute(this::load);
					}));
					y += 24;
				}
				btn("New spell", 10, this.height - 50, 90, () -> Minecraft.getInstance().gui.setScreen(new Creator(null)));
			}
			if (tab == 1) btn("Add journal entry: paste", 10, this.height - 50, 170, () -> paste(400, txt -> Srv.run(p -> {
				BookOfShadows bk = WitchcraftService.book(p.getUUID());
				bk.log(java.time.LocalDate.now() + ": " + txt, bk.journal, 300);
				bk.log(java.time.LocalDate.now() + " (" + LunarCalendar.phase(Instant.now()) + "): " + txt, bk.lunarNotes, 300);
				bk.save();
				Minecraft.getInstance().execute(this::load);
			})));
			btn("Ritual calendar", 190, this.height - 50, 110, () -> Minecraft.getInstance().gui.setScreen(new Calendar()));
			if (page > 0) btn("<", this.width - 80, this.height - 50, 30, () -> {
				page--;
				refresh();
			});
			btn(">", this.width - 46, this.height - 50, 30, () -> {
				page++;
				refresh();
			});
			closeButton();
		}

		@Override
		protected void body(GuiGraphicsExtractor g) {
			int y = 48;
			if (tab == 0) {
				for (int i = page * 7; i < Math.min(spells.size(), page * 7 + 7); i++) {
					Spell s = spells.get(i);
					line(g, "\u00a7d" + s.name + "\u00a7r [" + s.folder + "] \"" + s.incantation + "\"", 10, y, 0xffe0e0e0);
					String ing = s.ingredients.isEmpty() ? "no ingredients" : String.join(", ", s.ingredients.entrySet().stream().map(e -> e.getValue() + "x " + e.getKey().substring(e.getKey().indexOf(':') + 1).replace('_', ' ')).toList());
					line(g, "   " + s.effect.description + " | " + ing + (s.moonPhase >= 0 ? " | prefers " + LunarCalendar.PHASES[s.moonPhase] : ""), 10, y + 10, 0xff9a9aaa);
					y += 24;
				}
				g.text(this.font, "Hold a Wooden Wand or this book and say/type the incantation in chat to cast.", 10, this.height - 76, 0xff909090);
			} else {
				List<String> l = tab == 1 ? journal : tab == 2 ? history : herbs;
				for (int i = Math.max(0, l.size() - 1 - page * 14); i >= 0 && y < this.height - 64; i--) {
					line(g, l.get(i), 10, y, 0xffd8d8d8);
					y += 11;
				}
			}
			g.text(this.font, NOTE, 10, this.height - 64, 0xff808080);
		}
	}

	static final class Creator extends OmniScreen {
		private final Spell s;
		private List<String> errors = List.of();
		private static final String[] PARTICLES = {"enchant", "glow", "heart", "flame"};
		private static final String[] SOUNDS = {"amethyst", "bell"};

		Creator(Spell existing) {
			super("SPELL CREATION TABLE  -  ZMF SpellCreator V1");
			if (existing != null) s = Spell.fromMap(existing.toMap());
			else {
				s = new Spell();
				s.name = "My Spell";
				s.incantation = "";
				s.tools.add("zmf_omniverse:wooden_wand");
			}
		}

		@Override
		protected void init() {
			int x = 10, w = 150, y = 24;
			btn("Name: paste", x, y, w, () -> paste(48, t -> s.name = t));
			btn("Incantation: paste", x + 154, y, w, () -> paste(160, t -> s.incantation = t));
			btn("Description: paste", x + 308, y, w, () -> paste(300, t -> s.description = t));
			y += 22;
			btn("Intention: paste", x, y, w, () -> paste(200, t -> s.intention = t));
			btn("Category", x + 154, y, w, () -> s.category = next(s.category));
			btn("Folder: paste", x + 308, y, w, () -> paste(30, t -> s.folder = t));
			y += 22;
			btn("Effect", x, y, w, () -> s.effect = next(s.effect));
			btn("Target: self/area", x + 154, y, w, () -> s.target = next(s.target));
			btn("Casting place", x + 308, y, w, () -> s.place = next(s.place));
			y += 22;
			btn("Effect time -", x, y, 73, () -> s.effectSeconds = Math.max(5, s.effectSeconds - 30));
			btn("Effect time +", x + 77, y, 73, () -> s.effectSeconds = Math.min(1800, s.effectSeconds + 30));
			btn("Cooldown -", x + 154, y, 73, () -> s.cooldownSeconds = Math.max(10, s.cooldownSeconds - 30));
			btn("Cooldown +", x + 231, y, 73, () -> s.cooldownSeconds = Math.min(86400, s.cooldownSeconds + 30));
			btn("Ritual time", x + 308, y, w, () -> s.ritualSeconds = s.ritualSeconds >= 60 ? 0 : s.ritualSeconds + 10);
			y += 22;
			btn("Moon phase", x, y, w, () -> s.moonPhase = s.moonPhase >= 7 ? -1 : s.moonPhase + 1);
			btn("Particles", x + 154, y, w, () -> s.particles = PARTICLES[(java.util.Arrays.asList(PARTICLES).indexOf(s.particles) + 1) % PARTICLES.length]);
			btn("Sound", x + 308, y, w, () -> s.sound = SOUNDS[(java.util.Arrays.asList(SOUNDS).indexOf(s.sound) + 1) % SOUNDS.length]);
			y += 22;
			btn("Add held item as ingredient", x, y, 228, () -> {
				ItemStack st = Minecraft.getInstance().player.getMainHandItem();
				if (st.isEmpty()) status = "Hold the ingredient in your main hand.";
				else {
					String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
					s.ingredients.merge(id, 1, Integer::sum);
				}
			});
			btn("Add held item as tool", x + 232, y, 150, () -> {
				ItemStack st = Minecraft.getInstance().player.getMainHandItem();
				if (!st.isEmpty()) {
					String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
					if (!s.tools.contains(id)) s.tools.add(id);
				}
			});
			btn("Clear ingredients+tools", x + 386, y, 150, () -> {
				s.ingredients.clear();
				s.tools.clear();
			});
			btn("SAVE TO BOOK OF SHADOWS", 10, this.height - 50, 200, () -> Srv.call(p -> WitchcraftService.saveSpell(p, s), errs -> {
				errors = errs;
				status = errs.isEmpty() ? "Saved \"" + s.name + "\". Say the incantation with your wand in hand to cast." : "Fix: " + errs.get(0);
			}));
			btn("Book of Shadows", 214, this.height - 50, 120, () -> Minecraft.getInstance().gui.setScreen(new Book()));
			closeButton();
		}

		@Override
		protected void body(GuiGraphicsExtractor g) {
			int y = 162;
			String ing = s.ingredients.isEmpty() ? "(none)" : String.join(", ", s.ingredients.entrySet().stream().map(e -> e.getValue() + "x " + e.getKey()).toList());
			String[] l = {"Name: " + s.name + "   Category: " + s.category + "   Folder: " + s.folder, "Incantation: \"" + s.incantation + "\"",
					"Effect: " + s.effect + " - " + s.effect.description + "  (" + s.target + ")", "Description: " + s.description + "   Intention: " + s.intention,
					String.format(Locale.ROOT, "Effect %d s, cooldown %d s, ritual %d s, place %s, moon %s", s.effectSeconds, s.cooldownSeconds, s.ritualSeconds, s.place,
							s.moonPhase < 0 ? "any" : LunarCalendar.PHASES[s.moonPhase] + (Omniverse.config().moonAffectsSpells ? " (x1.5 then, x0.75 otherwise)" : " (moon effects off)")),
					"Ingredients (consumed): " + ing, "Tools (carried): " + String.join(", ", s.tools), "Visuals: " + s.particles + " particles, " + s.sound + " sound"};
			for (String t : l) {
				line(g, t, 10, y, 0xffe0e0e0);
				y += 11;
			}
			g.text(this.font, NOTE + " Relationship spells cannot control other characters.", 10, this.height - 64, 0xff808080);
		}
	}

	static final class Calendar extends OmniScreen {
		private final List<String> rows = new ArrayList<>();

		Calendar() {
			super("RITUAL CALENDAR  -  real astronomy");
			Instant now = Instant.now();
			DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE d MMM yyyy HH:mm", Locale.ROOT).withZone(ZoneId.systemDefault());
			rows.add("Tonight: " + LunarCalendar.phase(now) + String.format(Locale.ROOT, " (%.0f%% lit, day %.1f of 29.5)",
					com.zmftech.omniverse.core.sky.Astronomy.moonIllumination(now) * 100, com.zmftech.omniverse.core.sky.Astronomy.preciseMoonAge(now)));
			rows.add("");
			rows.add("Coming moon phases:");
			for (LunarCalendar.Event e : LunarCalendar.nextPrincipalPhases(now, 8)) rows.add("  " + f.format(e.when()) + "  " + e.name());
			rows.add("");
			rows.add("Solstices and equinoxes:");
			for (LunarCalendar.Event e : LunarCalendar.nextSeasons(now, 4)) rows.add("  " + f.format(e.when()) + "  " + e.name());
		}

		@Override
		protected void init() {
			OmniConfig c = Omniverse.config();
			btn("Moon affects spells: " + (c.moonAffectsSpells ? "ON" : "OFF"), 10, this.height - 50, 180, () -> {
				c.moonAffectsSpells = !c.moonAffectsSpells;
				Omniverse.saveConfig();
				refresh();
			});
			btn("Real-world sky sync: " + (c.realSkyTime ? "ON" : "OFF"), 194, this.height - 50, 170, () -> {
				c.realSkyTime = !c.realSkyTime;
				Omniverse.saveConfig();
				refresh();
			});
			closeButton();
		}

		@Override
		protected void body(GuiGraphicsExtractor g) {
			int y = 26;
			for (String r : rows) {
				g.text(this.font, r, 10, y, 0xffe0e0f0);
				y += 11;
			}
			g.text(this.font, "Times are computed from orbital models on this PC (within about an hour). Lunar spell bonuses are fictional.", 10, this.height - 64, 0xff808080);
		}
	}

	static Map<String, Integer> empty() {
		return new LinkedHashMap<>();
	}
}
