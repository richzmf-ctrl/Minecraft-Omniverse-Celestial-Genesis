package com.zmftech.realitycraft.client.show;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import com.zmftech.realitycraft.client.avatar.Portraits;
import com.zmftech.realitycraft.core.show.Comp;
import com.zmftech.realitycraft.core.show.Guest;
import com.zmftech.realitycraft.core.show.Season;
import com.zmftech.realitycraft.core.show.Series;
import com.zmftech.realitycraft.core.show.View;
import com.zmftech.realitycraft.show.ShowNet;

/** The control room of the reality show: the next step, the cast, the story so far and the series history. */
public class ShowScreen extends Screen {
	static final int GOLD = 0xFFE6C264, RED = 0xFFB5202A, TEXT = 0xFFE9E5DC, DIM = 0xFFA9A69E, BLUE = 0xFF6FB6E8, GREEN = 0xFF7FCB78;
	private static int tab;
	/** Settings of the next season, kept while the game runs. */
	private static final ShowNet.Setup SETUP = new ShowNet.Setup();
	private final List<Integer> picked = new ArrayList<>();
	private int left, top, w, h, scroll, sure;
	private int gridX, gridY, cols;
	private EditBox title, name;

	public ShowScreen() {
		super(Component.translatable("screen.realitycraft.show"));
	}

	static Component tr(String key, Object... a) {
		return Component.translatable("ui.realitycraft.show_" + key, a);
	}

	/** New data, same moment. */
	void refresh() {
		picked.removeIf(i -> i >= ClientShow.view.cast.size());
		rebuildWidgets();
	}

	/** The show moved on. */
	void step() {
		picked.clear();
		if (tab != 2) tab = 0;
		scroll = 0;
		rebuildWidgets();
	}

	private Button button(Component c, int x, int y, int bw, Runnable r) {
		return addRenderableWidget(Button.builder(c, b -> r.run()).bounds(x, y, bw, 20).build());
	}

	@Override
	protected void init() {
		w = Math.min(width - 10, 500);
		h = Math.min(height - 10, 292);
		left = (width - w) / 2;
		top = (height - h) / 2;
		View v = ClientShow.view;
		if (v == null) return;
		String[] tabs = {"tab_now", "tab_cast", "tab_story", "tab_series"};
		for (int i = 0; i < 4; i++) {
			int t = i;
			button(tr(tabs[i]), left + w - 4 * 56 - 2 + i * 56, top + 4, 54, () -> {
				tab = t;
				scroll = 0;
				rebuildWidgets();
			}).active = tab != i;
		}
		cols = Math.max(4, (w - 142) / 44);
		gridX = left + 8;
		gridY = top + 92;
		switch (tab) {
		case 0 -> {
			if (v.active) now(v);
			else setup(v);
		}
		case 3 -> series(v);
		default -> {
		}
		}
	}

	// ---- a new season ----

	private void setup(View v) {
		int x = left + 10, y = top + 48, half = (w - 28) / 2;
		String shown = SETUP.title.isEmpty() ? v.seriesTitle : SETUP.title;
		title = addRenderableWidget(new EditBox(font, x, y, half, 18, tr("series_title")));
		title.setMaxLength(32);
		title.setValue(shown);
		title.setResponder(s -> SETUP.title = s);
		name = addRenderableWidget(new EditBox(font, x + half + 8, y, half, 18, tr("your_name")));
		name.setMaxLength(Guest.MAX_NAME);
		name.setValue(SETUP.name.isEmpty() && minecraft.player != null ? minecraft.player.getGameProfile().name() : SETUP.name);
		name.setResponder(s -> SETUP.name = s);
		y += 26;
		CycleButton<Boolean> role = CycleButton.<Boolean>builder(b -> tr(b ? "host" : "compete"), SETUP.host).withValues(List.of(false, true)).create(x, y, half, 20, tr("role"), (b, q) -> SETUP.host = q);
		role.setTooltip(Tooltip.create(tr("role.tip")));
		addRenderableWidget(role);
		addRenderableWidget(CycleButton.<Integer>builder(q -> Component.literal(String.valueOf(q)), SETUP.size).withValues(List.of(6, 8, 10, 12, 14, 16)).create(x + half + 8, y, half, 20, tr("size"), (b, q) -> SETUP.size = q));
		y += 24;
		addRenderableWidget(CycleButton.<Integer>builder(q -> tr(q == 0 ? "easy" : q == 1 ? "normal" : "hard"), SETUP.difficulty).withValues(List.of(0, 1, 2)).create(x, y, half, 20, tr("difficulty"), (b, q) -> SETUP.difficulty = q));
		CycleButton<Boolean> t = CycleButton.onOffBuilder(SETUP.twists).create(x + half + 8, y, half, 20, tr("twists"), (b, q) -> SETUP.twists = q);
		t.setTooltip(Tooltip.create(tr("twists.tip")));
		addRenderableWidget(t);
		y += 24;
		CycleButton<Boolean> a = CycleButton.onOffBuilder(SETUP.allStars && v.alumni > 0).create(x, y, half, 20, tr("all_stars"), (b, q) -> SETUP.allStars = q);
		a.setTooltip(Tooltip.create(tr("all_stars.tip")));
		a.active = v.alumni > 0;
		addRenderableWidget(a);
		button(tr("start", v.number), left + w / 2 - 90, top + h - 30, 180, () -> {
			SETUP.title = title.getValue();
			SETUP.name = name.getValue();
			ClientShow.send(ShowNet.Action.START, 0, 0, 0, ClientShow.GSON.toJson(SETUP));
		});
	}

	// ---- the running season ----

	private int need(View v) {
		return switch (v.need) {
		case NOMINATE -> v.nominate;
		case VETO_USE, REPLACEMENT, VOTE, TIE, FINAL_EVICT, JURY_VOTE, HOST_VOTE -> 1;
		default -> 0;
		};
	}

	private void decide(int a, int b, int c) {
		ClientShow.send(ShowNet.Action.DECIDE, a, b, c, "");
	}

	private void now(View v) {
		int y = top + h - 26, x = left + 8, side = left + w - 126;
		if (!v.onSet) {
			button(tr("enter"), left + w / 2 - 80, y, 160, () -> ClientShow.send(ShowNet.Action.ENTER));
			return;
		}
		if (v.live) return;
		if (v.step == Season.Phase.FINISHED) {
			button(tr("new_season"), x, y, 120, () -> ClientShow.send(ShowNet.Action.END_SEASON));
			button(tr("leave"), x + 124, y, 100, () -> ClientShow.send(ShowNet.Action.LEAVE));
			return;
		}
		int n = need(v);
		if (n > 0) {
			Button ok = button(tr("confirm"), x, y, 100, () -> decide(picked.get(0), picked.size() > 1 ? picked.get(1) : -1, picked.size() > 2 ? picked.get(2) : -1));
			ok.active = picked.size() == n && v.options.containsAll(picked);
			if (v.need == Season.Need.VETO_USE) button(tr("keep_noms"), x + 104, y, 130, () -> decide(-1, -1, -1));
		} else if (v.need == Season.Need.SPEECH) {
			for (int i = 0; i < 3; i++) {
				int k = i;
				button(tr("speech_" + i), x + i * 118, y, 116, () -> decide(k, 0, 0));
			}
		} else if (v.need == Season.Need.COMP) {
			button(tr("play"), x, y, 120, () -> ClientShow.send(ShowNet.Action.PLAY));
			button(tr("throw_it"), x + 124, y, 110, () -> ClientShow.send(ShowNet.Action.THROW));
		} else if (v.compPhase) {
			if (v.compWorld) button(tr("watch"), x, y, 110, () -> ClientShow.send(ShowNet.Action.PLAY));
			button(tr("next_watch"), v.compWorld ? x + 114 : x, y, 130, () -> ClientShow.send(ShowNet.Action.NEXT));
		} else button(tr("next"), x, y, 120, () -> ClientShow.send(ShowNet.Action.NEXT));

		// right column: talking or producing
		int sy = top + 92;
		if (v.host) {
			for (int i = 0; i < 3; i++) {
				int k = i;
				button(tr("stir_" + i), side, sy, 118, () -> {
					ClientShow.send(ShowNet.Action.STIR, k, picked.get(0), k == 2 ? -1 : picked.get(1), "");
					picked.clear();
				}).active = v.energy > 0 && picked.size() >= (k == 2 ? 1 : 2);
				sy += 21;
			}
			sy += 4;
			for (int t : v.twists) {
				if (sy > top + h - 84) break;
				Button b = button(tr("twist_" + t), side, sy, 118, () -> ClientShow.send(ShowNet.Action.TWIST, t, picked.isEmpty() ? -1 : picked.get(0), 0, ""));
				b.active = t != Season.Twist.IMMUNITY.ordinal() || picked.size() == 1;
				sy += 21;
			}
			if (v.compPhase) addRenderableWidget(CycleButton.<Integer>builder(q -> Component.literal(Comp.values()[q].title), v.compIndex).withValues(List.of(0, 1, 2, 3, 4, 5)).displayOnlyValue().create(side, top + h - 50, 118, 20, tr("pick_comp"),
					(b, q) -> ClientShow.send(ShowNet.Action.PICK_COMP, q, 0, 0, "")));
		} else if (n == 0 && picked.size() == 1 && picked.get(0) != v.me && v.cast.get(picked.get(0)).status == Guest.Status.IN && v.me >= 0 && v.cast.get(v.me).status == Guest.Status.IN) {
			button(Component.translatable("screen.realitycraft.show_talk"), side, top + h - 50, 118, () -> minecraft.gui.setScreen(new TalkScreen(picked.get(0))));
		}
		button(tr("leave"), side, y, 118, () -> ClientShow.send(ShowNet.Action.LEAVE));
	}

	private void series(View v) {
		if (!v.active || v.live) return;
		button(sure > 0 ? tr("end_sure") : tr("end"), left + w - 138, top + h - 26, 130, () -> {
			if (sure++ > 0) {
				sure = 0;
				tab = 0;
				ClientShow.send(ShowNet.Action.END_SEASON);
			} else rebuildWidgets();
		});
	}

	// ---- drawing ----

	private static int colour(View v, int i) {
		View.Card c = v.cast.get(i);
		if (c.status == Guest.Status.WINNER) return GOLD;
		if (c.status != Guest.Status.IN) return 0xFF4A4C52;
		if (v.nominees.contains(i)) return 0xFFE0303A;
		if (i == v.hoh) return GOLD;
		if (i == v.veto) return BLUE;
		return 0xFF3A404C;
	}

	private static Component role(View v, int i) {
		View.Card c = v.cast.get(i);
		return switch (c.status) {
		case WINNER -> tr("winner");
		case RUNNER_UP -> tr("runner_up");
		case JURY -> tr("jury");
		case OUT -> tr("out");
		default -> v.nominees.contains(i) ? tr("nominated") : i == v.hoh ? tr("hoh") : i == v.veto ? tr("veto") : i == v.immune ? tr("safe") : i == v.me ? tr("you") : c.ally ? tr("ally") : Component.empty();
		};
	}

	static void picture(GuiGraphicsExtractor g, View.Card c, int x, int y, int s) {
		Identifier id = Portraits.get(c.avatar, c.human, c.status == Guest.Status.OUT || c.status == Guest.Status.JURY);
		if (id == null) g.fill(x, y, x + s, y + s, 0xFF2A313C);
		else g.blit(id, x, y, x + s, y + s, 0f, 1f, 0f, 1f);
	}

	private String clip(String s, int max) {
		return font.width(s) <= max ? s : font.plainSubstrByWidth(s, max - 5) + "..";
	}

	private void grid(GuiGraphicsExtractor g, View v) {
		boolean choosing = need(v) > 0;
		for (int i = 0; i < v.cast.size(); i++) {
			View.Card c = v.cast.get(i);
			int x = gridX + i % cols * 44, y = gridY + i / cols * 56;
			boolean on = picked.contains(i), off = choosing && !v.options.contains(i);
			g.fill(x, y, x + 41, y + 53, on ? 0xFF4F6F3F : 0xFF20242C);
			g.outline(x, y, 41, 53, on ? GREEN : colour(v, i));
			picture(g, c, x + 2, y + 2, 37);
			if (c.mood != 0 && !v.host && c.status == Guest.Status.IN) for (int k = 0; k < Math.abs(c.mood); k++) g.fill(x + 33 - k * 6, y + 4, x + 37 - k * 6, y + 8, c.mood > 0 ? 0xFF6FD06A : 0xFFE0484A);
			g.centeredText(font, clip(c.name, 39), x + 20, y + 42, c.status == Guest.Status.IN || c.status == Guest.Status.WINNER ? TEXT : DIM);
			if (off) g.fill(x, y, x + 41, y + 53, 0xA0101218);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fill(0, 0, width, height, 0x70080A0E);
		g.fill(left, top, left + w, top + h, 0xF014161B);
		g.fill(left, top, left + w, top + 28, 0xFF1C1F26);
		g.fill(left, top, left + w, top + 2, RED);
		g.fill(left, top + 27, left + w, top + 28, 0x80E6C264);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		View v = ClientShow.view;
		if (v == null) return;
		g.text(font, clip(v.active ? v.title : v.seriesTitle, w - 250), left + 8, top + 6, GOLD);
		g.text(font, v.active ? "Season " + v.number + "  \u00b7  Week " + v.week : "Season " + v.number, left + 8, top + 16, DIM);
		switch (tab) {
		case 0 -> {
			if (v.active) drawNow(g, v);
			else drawSetup(g, v);
		}
		case 1 -> drawCast(g, v);
		case 2 -> drawStory(g, v);
		default -> drawSeries(g, v);
		}
	}

	private void drawSetup(GuiGraphicsExtractor g, View v) {
		int half = (w - 28) / 2;
		g.text(font, tr("series_title"), left + 10, top + 36, DIM);
		g.text(font, tr("your_name"), left + 18 + half, top + 36, DIM);
		g.textWithWordWrap(font, tr("start_note"), left + 10, top + 156, w - 20, DIM);
		if (v.alumni > 0) g.text(font, tr("alumni", v.alumni), left + 18 + half, top + 128, DIM);
	}

	private void drawNow(GuiGraphicsExtractor g, View v) {
		// cue card
		g.fill(left + 8, top + 34, left + w - 8, top + 86, 0xFF23314F);
		g.fill(left + 8, top + 34, left + 11, top + 86, GOLD);
		g.text(font, v.phase, left + 17, top + 39, GOLD);
		g.textWithWordWrap(font, Component.literal("\u201c" + v.cue + "\u201d"), left + 17, top + 51, w - 34, TEXT);
		grid(g, v);
		int side = left + w - 126;
		if (!v.onSet) g.text(font, tr("not_there"), left + 8, top + h - 40, DIM);
		else if (v.live) g.text(font, tr("live_now"), left + 8, top + h - 20, GOLD);
		else {
			Component c = switch (v.need) {
			case NOMINATE -> tr("pick_nominees", v.nominate);
			case VETO_USE -> tr("pick_veto");
			case REPLACEMENT -> tr("pick_replacement");
			case VOTE -> tr("pick_vote");
			case HOST_VOTE -> tr("pick_host_vote");
			case TIE -> tr("pick_tie");
			case FINAL_EVICT -> tr("pick_final");
			case JURY_VOTE -> tr("pick_jury");
			case SPEECH -> tr("pick_speech");
			default -> v.compPhase ? Component.literal(v.comp + ": " + v.compRules) : Component.empty();
			};
			List<FormattedCharSequence> l = font.split(c, w - 146);
			int y = top + h - 30 - l.size() * 10;
			for (FormattedCharSequence s : l) {
				g.text(font, s, left + 8, y, v.need == Season.Need.NONE ? DIM : GOLD);
				y += 10;
			}
		}
		if (v.step != Season.Phase.FINISHED && !v.live && v.onSet) {
			if (v.host) g.text(font, tr("energy_host", v.energy), side - 4, top + h - 62, v.energy > 0 ? GREEN : DIM);
			else info(g, v, side, top + 92);
		}
	}

	/** Right column in compete mode: the selected houseguest, or your alliances. */
	private void info(GuiGraphicsExtractor g, View v, int x, int y) {
		if (picked.size() == 1) {
			int i = picked.get(0);
			View.Card c = v.cast.get(i);
			g.text(font, c.name, x, y, GOLD);
			g.text(font, clip(c.job, 118), x, y + 11, DIM);
			g.text(font, role(v, i), x, y + 23, TEXT);
			g.text(font, tr("wins", c.hohWins, c.vetoWins), x, y + 34, DIM);
			if (i != v.me && c.status == Guest.Status.IN) {
				g.text(font, tr("feels"), x, y + 48, DIM);
				String[] m = {"Can't stand you", "Wary of you", "Neutral", "Likes you", "Adores you"};
				g.text(font, m[c.mood + 2], x, y + 59, c.mood > 0 ? GREEN : c.mood < 0 ? 0xFFE0686A : TEXT);
			}
			return;
		}
		g.text(font, tr("energy", v.energy), x, y, v.energy > 0 ? GREEN : DIM);
		g.text(font, tr("pacts"), x, y + 14, GOLD);
		int py = y + 26;
		for (String p : v.pacts) for (FormattedCharSequence s : font.split(Component.literal(p), 118)) {
			if (py > top + h - 60) return;
			g.text(font, s, x, py, TEXT);
			py += 10;
		}
		if (v.pacts.isEmpty()) g.text(font, "-", x, py, DIM);
	}

	private void drawCast(GuiGraphicsExtractor g, View v) {
		int rows = Math.max(1, (h - 40) / 30), cw = (w - 20) / 2;
		for (int i = 0; i < v.cast.size(); i++) {
			int x = left + 8 + i / rows * (cw + 4), y = top + 34 + i % rows * 30;
			if (i / rows > 1) break;
			View.Card c = v.cast.get(i);
			g.fill(x, y, x + cw, y + 28, 0xFF20242C);
			g.fill(x, y, x + 2, y + 28, colour(v, i));
			picture(g, c, x + 4, y + 1, 26);
			g.text(font, clip(c.name + "  " + role(v, i).getString(), cw - 36), x + 34, y + 4, c.status == Guest.Status.IN ? TEXT : DIM);
			String s = c.job + (c.type.isEmpty() || c.human ? "" : ", " + c.type) + "  \u00b7  " + tr("wins", c.hohWins, c.vetoWins).getString() + (c.place > 0 ? "  \u00b7  " + tr("place", c.place).getString() : "") + (c.seasons > 0 ? "  \u00b7  " + tr("returning").getString() : "");
			g.text(font, clip(s, cw - 36), x + 34, y + 15, DIM);
		}
	}

	private void drawStory(GuiGraphicsExtractor g, View v) {
		if (v.log.isEmpty()) {
			g.text(font, tr("no_story"), left + 10, top + 40, DIM);
			return;
		}
		int y = top + h - 14 + scroll, min = top + 32;
		g.enableScissor(left + 4, min, left + w - 4, top + h - 4);
		for (int i = v.log.size() - 1; i >= 0 && y > min - 40; i--) {
			Season.Entry e = v.log.get(i);
			String t = e.kind == Season.Kind.DIARY && e.who >= 0 ? v.cast.get(e.who).name + ": \u201c" + e.text + "\u201d" : e.text;
			List<FormattedCharSequence> l = font.split(Component.literal(t), w - 60);
			int c = switch (e.kind) {
			case NEWS -> GOLD;
			case COMP -> GREEN;
			case DIARY -> 0xFFC9A6E8;
			case HOUSE -> BLUE;
			default -> TEXT;
			};
			y -= l.size() * 10 - 10;
			int q = y;
			for (FormattedCharSequence s : l) {
				g.text(font, s, left + 46, q, c);
				q += 10;
			}
			g.text(font, "W" + e.week, left + 12, y, DIM);
			y -= 13;
		}
		g.disableScissor();
	}

	private void drawSeries(GuiGraphicsExtractor g, View v) {
		g.text(font, v.seriesTitle, left + 10, top + 36, GOLD);
		if (v.past.isEmpty()) g.text(font, tr("no_past"), left + 10, top + 52, DIM);
		int y = top + 52;
		for (int i = v.past.size() - 1; i >= 0 && y < top + h - 44; i--) {
			Series.Past p = v.past.get(i);
			g.text(font, tr(p.won ? "past_you" : "past_line", p.won ? new Object[]{p.number, p.votesFor, p.votesAgainst, p.runnerUp} : new Object[]{p.number, p.winner, p.votesFor, p.votesAgainst, p.runnerUp}), left + 10, y, p.won ? GREEN : TEXT);
			g.text(font, tr("past_fav", p.favourite), left + 22, y + 11, DIM);
			y += 26;
		}
		if (v.alumni > 0) g.text(font, tr("alumni", v.alumni), left + 10, top + h - 20, DIM);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (super.mouseClicked(e, twice)) return true;
		View v = ClientShow.view;
		if (tab != 0 || v == null || !v.active) return false;
		int cx = (int) e.x() - gridX, cy = (int) e.y() - gridY;
		if (cx < 0 || cy < 0 || cx % 44 > 41 || cy % 56 > 53 || cx / 44 >= cols) return false;
		int i = cy / 56 * cols + cx / 44, n = need(v);
		if (i >= v.cast.size() || n > 0 && !v.options.contains(i)) return false;
		if (!picked.remove((Integer) i)) {
			int max = n > 0 ? n : v.host ? 2 : 1;
			while (picked.size() >= max) picked.remove(0);
			picked.add(i);
		}
		rebuildWidgets();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (tab == 2) {
			scroll = Math.max(0, scroll + (int) (dy * 20));
			return true;
		}
		return super.mouseScrolled(x, y, dx, dy);
	}

	/** The integrated server has to keep running while a step is played. */
	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Used by the automated screenshots. */
	public void show(int page, int... select) {
		tab = page;
		picked.clear();
		for (int i : select) picked.add(i);
		rebuildWidgets();
	}
}
