package com.zmftech.realitycraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import com.zmftech.realitycraft.RealityCraft;

/** Winter mood around the player. Purely visual: no blocks, biomes or weather are changed. */
final class Atmosphere {
	private static int windIn = 200;

	private Atmosphere() {
	}

	private static boolean wintry(Minecraft mc, BlockPos p) {
		Biome b = mc.level.getBiome(p).value();
		// never pretend that deserts, jungles or the Nether are cold
		return b.coldEnoughToSnow(p, mc.level.getSeaLevel()) || RealityCraftClient.CONFIG.winterTheme && b.getBaseTemperature() < .95f && mc.level.canSeeSky(BlockPos.containing(p.getX(), mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) + 1, p.getZ()));
	}

	static void tick(Minecraft mc) {
		ClientConfig c = RealityCraftClient.CONFIG;
		if (mc.level == null || mc.player == null || mc.isPaused()) return;
		BlockPos at = mc.player.blockPosition();
		boolean cold = wintry(mc, at), outside = mc.level.canSeeSky(at.above());
		RandomSource r = mc.level.getRandom();
		if (cold && c.driftingSnow && c.snowAmount > 0 && !mc.player.isUnderWater()) {
			int n = c.snowAmount * (c.profile.particles + 1) * 2;
			for (int i = 0; i < n; i++) {
				double x = mc.player.getX() + (r.nextDouble() - .5) * 26, z = mc.player.getZ() + (r.nextDouble() - .5) * 26, y = mc.player.getEyeY() + r.nextDouble() * 9 - 1;
				if (Math.abs(x - mc.player.getX()) < 2.5 && Math.abs(z - mc.player.getZ()) < 2.5) continue; // nothing right in front of the eyes
				if (y < mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z))) continue;
				mc.level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, .02 + r.nextGaussian() * .012, -.05 - r.nextDouble() * .03, r.nextGaussian() * .012);
			}
		}
		// never in front of a face in photo mode or in the front view
		boolean portrait = mc.gui.screen() instanceof com.zmftech.realitycraft.client.screen.PhotoScreen;
		if (cold && c.coldBreath && !portrait) {
			for (AbstractClientPlayer p : mc.level.players()) {
				if ((p.tickCount + p.getId() * 13) % 70 > 1 || p.isInvisible() || p.isUnderWater() || p.distanceToSqr(mc.player) > 400) continue;
				if (p == mc.player && mc.options.getCameraType() != net.minecraft.client.CameraType.THIRD_PERSON_BACK) continue;
				Vec3 look = p.getLookAngle(), m = p.getEyePosition().add(look.scale(.5)).add(0, -.1, 0);
				mc.level.addParticle(ParticleTypes.WHITE_SMOKE, m.x, m.y, m.z, look.x * .02, .008, look.z * .02);
			}
		}
		if (cold && outside && c.winterWind && c.windVolume > 0 && --windIn <= 0) {
			windIn = 420 + r.nextInt(700);
			mc.level.playLocalSound(mc.player.getX(), mc.player.getY() + 4, mc.player.getZ(), RealityCraft.SOUND_WIND, SoundSource.AMBIENT, c.windVolume / 100f, .9f + r.nextFloat() * .2f, false);
		}
	}
}
