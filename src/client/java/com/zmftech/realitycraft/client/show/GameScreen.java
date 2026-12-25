package com.zmftech.realitycraft.client.show;

import java.util.List;
import java.util.Random;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import com.zmftech.realitycraft.core.show.Comp;
import com.zmftech.realitycraft.show.ShowNet;

/** The three competitions that are played on a screen: quiz, light sequence and buzzer. */
public class GameScreen extends Screen {
	private static final int W = 330, H = 200;
	private static final int[] LIGHT = {0xFFE04848, 0xFF49B85A, 0xFF4B86E8, 0xFFE8C23C};
	private final ShowNet.Game game;
	private final Comp comp;
	private int left, top, ticks;
	private boolean begun, sent;
	// quiz
	private int question;
	private final StringBuilder answers = new StringBuilder();
	// memory
	private int[] order = new int[12];
	private int round = 1, shown, input, lit = -1, wait = 20;
	private boolean mine;
	// buzzer
	private int buzz, faults, state, delay;
	private long green, total;
	private String note = "";
	private final Random random;

	public GameScreen(ShowNet.Game g) {
		super(Component.translatable("screen.realitycraft.show_game"));
		game = g;
		comp = Comp.values()[g.comp];
		random = new Random(g.seed);
		for (int i = 0; i < order.length; i++) {
			do order[i] = random.nextInt(4);
			while (i > 1 && order[i] == order[i - 1] && order[i] == order[i - 2]);
		}
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = (height - H) / 2;
		if (!begun) {
			addRenderableWidget(Button.builder(ShowScreen.tr("begin"), b -> {
				begun = true;
				ticks = 0;
				if (comp == Comp.BUZZER) arm();
				rebuildWidgets();
			}).bounds(left + W / 2 - 60, top + H - 34, 120, 20).build());
			return;
		}
		if (comp == Comp.QUIZ && question < game.questions.size()) {
			List<String> a = game.answers.get(question);
			for (int i = 0; i < a.size(); i++) {
				int k = i;
				addRenderableWidget(Button.builder(Component.literal(a.get(i)), b -> {
					answers.append(answers.isEmpty() ? "" : ",").append(k);
					question++;
					if (question >= game.questions.size()) send(answers + ";" + ticks * 50);
					else rebuildWidgets();
				}).bounds(left + 40, top + 88 + i * 24, W - 80, 20).build());
			}
		}
	}

	private void send(String result) {
		if (sent) return;
		sent = true;
		clearWidgets();
		ClientShow.send(ShowNet.Action.RESULT, 0, 0, 0, result);
	}

	private void beep(float pitch) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EXPERIENCE_ORB_PICKUP), pitch, .5f));
	}

	private void arm() {
		state = 0;
		delay = 30 + random.nextInt(60);
	}

	@Override
	public void tick() {
		super.tick();
		if (!begun || sent) return;
		ticks++;
		if (comp == Comp.MEMORY && !mine) {
			if (--wait > 0) {
				if (wait == 4) lit = -1;
				return;
			}
			if (shown < round) {
				lit = order[shown++];
				beep(.7f + lit * .2f);
				wait = Math.max(9, 16 - round / 2);
			} else {
				lit = -1;
				mine = true;
				input = 0;
			}
		} else if (comp == Comp.MEMORY && lit >= 0 && --wait <= 0) lit = -1;
		if (comp == Comp.BUZZER && state == 0 && --delay <= 0) {
			state = 1;
			green = System.nanoTime();
			beep(1.6f);
		}
		if (comp == Comp.BUZZER && state == 2 && --delay <= 0) {
			if (buzz >= 5) send(total / 5 + "," + faults);
			else arm();
		}
	}

	private void hit() {
		if (comp != Comp.BUZZER || !begun || sent || state == 2) return;
		if (state == 0) {
			faults++;
			note = ShowScreen.tr("buzz_early").getString();
			total += 700;
		} else {
			long ms = (System.nanoTime() - green) / 1_000_000;
			total += Math.min(2000, ms);
			note = ms + " ms";
		}
		buzz++;
		state = 2;
		delay = 22;
	}

	private void press(int c) {
		if (!mine) return;
		lit = c;
		wait = 5;
		beep(.7f + c * .2f);
		if (order[input] != c) {
			send(String.valueOf(round - 1));
			return;
		}
		if (++input < round) return;
		if (round >= 11) {
			send("11");
			return;
		}
		round++;
		shown = 0;
		mine = false;
		wait = 18;
	}

	private int pad(double x, double y) {
		int px = left + W / 2 - 62, py = top + 56;
		for (int i = 0; i < 4; i++) {
			int bx = px + i % 2 * 64, by = py + i / 2 * 64;
			if (x >= bx && x < bx + 60 && y >= by && y < by + 60) return i;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (super.mouseClicked(e, twice)) return true;
		if (!begun || sent) return false;
		if (comp == Comp.MEMORY && pad(e.x(), e.y()) >= 0) press(pad(e.x(), e.y()));
		hit();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (begun && comp == Comp.BUZZER && e.key() == InputConstants.KEY_SPACE) {
			hit();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fill(0, 0, width, height, 0x90080A0E);
		g.fill(left, top, left + W, top + H, 0xF514161B);
		g.fill(left, top, left + W, top + 2, ShowScreen.GOLD);
		if (comp == Comp.BUZZER && begun && !sent) g.fill(left + 60, top + 60, left + W - 60, top + 150, state == 1 ? 0xFF3FBF55 : state == 0 ? 0xFF9A2028 : 0xFF2A313C);
		if (comp == Comp.MEMORY && begun) for (int i = 0; i < 4; i++) {
			int x = left + W / 2 - 62 + i % 2 * 64, y = top + 56 + i / 2 * 64;
			g.fill(x, y, x + 60, y + 60, lit == i ? LIGHT[i] : LIGHT[i] & 0xFFFFFF | 0x48000000);
			g.outline(x, y, 60, 60, lit == i ? 0xFFFFFFFF : 0xFF3A404C);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int mid = left + W / 2;
		g.centeredText(font, comp.title, mid, top + 12, ShowScreen.GOLD);
		if (!begun) {
			g.textWithWordWrap(font, Component.literal(comp.rules), left + 24, top + 48, W - 48, ShowScreen.TEXT);
			if (comp == Comp.BUZZER) g.centeredText(font, ShowScreen.tr("buzz_help"), mid, top + 100, ShowScreen.DIM);
			return;
		}
		if (sent) {
			g.centeredText(font, ShowScreen.tr("game_done"), mid, comp == Comp.MEMORY ? top + H - 14 : top + 90, ShowScreen.TEXT);
			return;
		}
		switch (comp) {
		case QUIZ -> {
			g.centeredText(font, ShowScreen.tr("quiz_of", question + 1), mid, top + 30, ShowScreen.DIM);
			g.textWithWordWrap(font, Component.literal(game.questions.get(question)), left + 40, top + 50, W - 80, ShowScreen.TEXT);
		}
		case MEMORY -> {
			g.centeredText(font, ShowScreen.tr("memory_round", round), mid, top + 26, ShowScreen.DIM);
			g.centeredText(font, ShowScreen.tr(mine ? "memory_turn" : "memory_watch"), mid, top + 39, ShowScreen.TEXT);
		}
		default -> {
			g.centeredText(font, ShowScreen.tr("buzz_round", Math.min(5, buzz + (state == 2 ? 0 : 1))), mid, top + 36, ShowScreen.DIM);
			g.centeredText(font, state == 1 ? ShowScreen.tr("buzz_now") : state == 0 ? ShowScreen.tr("buzz_wait") : Component.literal(note), mid, top + 100, 0xFFFFFFFF);
		}
		}
	}

	/** Leaving a competition counts as losing it. */
	@Override
	public void onClose() {
		if (!sent) ClientShow.send(ShowNet.Action.THROW);
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
