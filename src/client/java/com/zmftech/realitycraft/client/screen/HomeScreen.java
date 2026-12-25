package com.zmftech.realitycraft.client.screen;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import com.zmftech.realitycraft.client.Performance;
import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.core.QualityProfile;

public class HomeScreen extends RcScreen {
	public HomeScreen() {
		super("home");
	}

	@Override
	protected String page() {
		return "home";
	}

	@Override
	protected void build() {
		y = top + 104;
		int i = 0, w = (cw - 12) / 4;
		for (QualityProfile p : new QualityProfile[]{QualityProfile.POTATO, QualityProfile.LOW, QualityProfile.BALANCED, QualityProfile.HIGH}) {
			button(Component.translatable("profile.realitycraft." + p.name().toLowerCase(Locale.ROOT)), cx + i++ * (w + 4), w, () -> {
				Performance.apply(p);
				rebuildWidgets();
			}).active = RealityCraftClient.CONFIG.profile != p;
		}
		row();
		button(tr("wizard"), cx, half(), () -> minecraft.gui.setScreen(new PerformanceScreen()));
		button(tr("open_photo"), second(), half(), () -> minecraft.gui.setScreen(new PhotoScreen())).active = minecraft.level != null;
		row();
		button(Component.translatable("screen.realitycraft.show"), cx, cw, com.zmftech.realitycraft.client.RealityCraftClient::openShow).active = minecraft.level != null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		LocalDate d = LocalDate.now(), x = LocalDate.of(d.getYear(), 12, 25);
		if (d.isAfter(x)) x = x.plusYears(1);
		long n = ChronoUnit.DAYS.between(d, x);
		g.text(font, tr("welcome"), cx, top + 34, TEXT);
		g.text(font, n == 0 ? tr("christmas_today") : tr("days_left", n), cx, top + 47, GOLD);
		g.textWithWordWrap(font, tr("home_help"), cx, top + 62, cw, DIM);
		g.text(font, tr("quality"), cx, top + 93, TEXT);
		g.textWithWordWrap(font, tr("home_tips"), cx, top + 178, cw, DIM);
	}
}
