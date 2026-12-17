package com.zmftech.omniverse.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import com.zmftech.omniverse.core.data.OmniStats;
import com.zmftech.omniverse.core.geo.VerticalScale;
import com.zmftech.omniverse.core.plan.ChunkPlan;
import com.zmftech.omniverse.mc.EarthChunkGenerator;
import com.zmftech.omniverse.mc.Omniverse;
import com.zmftech.omniverse.mc.OmniverseMod;

public class OmniverseClient implements ClientModInitializer {
	public static boolean hudEnabled = true;
	private static boolean pendingCinematicCheck;
	private static int waitTicks;

	@Override
	public void onInitializeClient() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide()) return InteractionResult.PASS;
			ItemStack stack = player.getItemInHand(hand);
			Minecraft mc = Minecraft.getInstance();
			com.zmftech.omniverse.core.vehicle.VehicleCatalog.Vehicle v = com.zmftech.omniverse.mc.OmniContent.VEHICLE_KEYS.get(stack.getItem());
			if (v != null) {
				VehicleClient.toggle(v);
				return InteractionResult.SUCCESS;
			}
			java.util.Map<String, net.minecraft.world.item.Item> I = com.zmftech.omniverse.mc.OmniContent.ITEMS;
			if (stack.is(I.get("human_creation_crystal"))) {
				mc.gui.setScreen(new HumanCreatorScreen());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("communication_device")) && !player.isShiftKeyDown()) {
				VoiceClient.toggle();
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("virtual_wallet")) || stack.is(I.get("seed_catalog"))) {
				mc.gui.setScreen(new StoreScreens.Directory());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("book_of_shadows"))) {
				mc.gui.setScreen(new WitchScreens.Book());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("ritual_calendar"))) {
				mc.gui.setScreen(new WitchScreens.Calendar());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("storage_performance_manager"))) {
				mc.gui.setScreen(new PerformanceScreen());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("earth_property_deed"))) {
				mc.gui.setScreen(new DeedScreen());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("voice_dna_editor"))) {
				mc.gui.setScreen(new VoiceEditorScreen(null));
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("communication_device")) || stack.is(I.get("local_ai_manager"))) {
				mc.gui.setScreen(new AiManagerScreen());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(I.get("realityskin_controller"))) {
				mc.gui.setScreen(new RealitySkinScreen());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(com.zmftech.omniverse.mc.OmniContent.ITEMS.get("observatory_lens"))) {
				mc.gui.setScreen(new ObservatoryScreen());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniverseMod.EARTH_ATLAS)) {
				mc.gui.setScreen(new EarthAtlasScreen());
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniverseMod.CELESTIAL_CONTROLLER)) {
				mc.gui.setScreen(new CelestialControllerScreen(CelestialControllerScreen.Tab.SPEED));
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniverseMod.DATA_MANAGER)) {
				mc.gui.setScreen(new CelestialControllerScreen(CelestialControllerScreen.Tab.DATA));
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!level.isClientSide() || player.isShiftKeyDown()) return InteractionResult.PASS;
			String appliance = com.zmftech.omniverse.mc.OmniContent.APPLIANCES.get(level.getBlockState(hit.getBlockPos()).getBlock());
			if (appliance == null) return InteractionResult.PASS;
			if (appliance.equals("spell_creation_table")) Minecraft.getInstance().gui.setScreen(new WitchScreens.Creator(null));
			else Minecraft.getInstance().gui.setScreen(new ApplianceScreen(appliance));
			return InteractionResult.SUCCESS;
		});
		ClientTickEvents.START_CLIENT_TICK.register(VehicleClient::tick);
		ClientTickEvents.END_CLIENT_TICK.register(VoiceClient::tick);
		com.zmftech.omniverse.mc.HumanService.SPEAKER = VoiceClient::speak;
		com.zmftech.omniverse.mc.SkinPack.onChanged = () -> Minecraft.getInstance().execute(OmniverseClient::enableHumanSkins);
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!level.isClientSide() || !player.getItemInHand(hand).is(com.zmftech.omniverse.mc.OmniContent.ITEMS.get("human_identity_viewer"))) return InteractionResult.PASS;
			Minecraft.getInstance().gui.setScreen(new IdentityScreen(entity.getUUID()));
			return InteractionResult.SUCCESS;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> VehicleClient.active = null);

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			pendingCinematicCheck = true;
			waitTicks = 0;
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!pendingCinematicCheck || client.player == null) return;
			if (client.gui.screen() != null) {
				if (++waitTicks < 600) return; // wait for the loading screen to close (max 30 s)
			}
			pendingCinematicCheck = false;
			maybeStartCinematic(client);
		});

		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, OmniverseMod.id("geo_hud"), OmniverseClient::hud);
	}

	private static void maybeStartCinematic(Minecraft client) {
		IntegratedServer server = client.getSingleplayerServer();
		EarthChunkGenerator gen = ClientGeo.generator();
		if (server == null || gen == null || !Omniverse.config().showOpeningCinematic) return;
		Path marker = server.getWorldPath(LevelResource.ROOT).resolve("zmf_omniverse").resolve("cinematic_seen");
		if (Files.exists(marker)) return;
		double[] g = ClientGeo.playerGeo();
		double lat = g == null ? gen.projection().originLat() : g[0], lon = g == null ? gen.projection().originLon() : g[1];
		client.gui.setScreen(new CelestialCinematicScreen(lat, lon, () -> {
			try {
				Files.createDirectories(marker.getParent());
				Files.writeString(marker, "seen\n");
			} catch (Exception ignored) {
			}
		}));
	}

	/** Turns on the local generated-skins folder pack and reloads textures (singleplayer HumanCreator skins). */
	static void enableHumanSkins() {
		try {
			Minecraft mc = Minecraft.getInstance();
			var repo = mc.getResourcePackRepository();
			repo.reload();
			String id = "file/" + com.zmftech.omniverse.mc.SkinPack.PACK_DIR;
			java.util.List<String> sel = new java.util.ArrayList<>(repo.getSelectedIds());
			if (!sel.contains(id)) sel.add(id);
			repo.setSelected(sel);
			mc.options.updateResourcePacks(repo);
		} catch (Throwable t) {
			ClientMsg.chat("[HumanCreator] Enable 'ZMF Omniverse Humans' in Options > Resource Packs to see generated skins (" + t.getMessage() + ").");
		}
	}

	private static void hud(GuiGraphicsExtractor g) {
		PerformanceScreen.frame();
		if (!hudEnabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		String vs = VoiceClient.status;
		if (!vs.isEmpty() && (VoiceClient.recording() || vs.startsWith("Heard") || vs.startsWith("Trans") || vs.startsWith("Didn") || vs.startsWith("Too") || vs.startsWith("No ") || vs.contains("failed") || vs.contains("needs"))) {
			int y = 30;
			g.fill(2, y - 2, 6 + mc.font.width(vs), y + 9, 0x80000000);
			g.text(mc.font, vs, 4, y, VoiceClient.recording() ? 0xffff5555 : 0xffd0ffd0);
		}
		String veh = VehicleClient.hud(mc.player);
		if (veh != null) {
			g.fill(2, 15, 6 + mc.font.width(veh), 26, 0x80000000);
			g.text(mc.font, veh, 4, 17, 0xffffe08a);
		}
		EarthChunkGenerator gen = ClientGeo.generator();
		if (gen == null) return;
		double[] ll = gen.projection().toGeo(mc.player.getX(), mc.player.getZ());
		String where = Double.isNaN(ll[0]) ? "beyond the projected Earth" : String.format(Locale.ROOT, "%.5f, %.5f", ll[0], ll[1]);
		int bx = (int) Math.floor(mc.player.getX()), bz = (int) Math.floor(mc.player.getZ());
		ChunkPlan p = gen.planner().recentPlan(bx >> 4, bz >> 4);
		String data = p == null ? "" : p.approximate ? "  |  APPROXIMATE CHUNK" : "  |  source data";
		String net = OmniStats.activeRequests.get() > 0 ? "  |  downloading " + OmniStats.activeRequests.get() : "";
		String text = "Earth " + where + String.format(Locale.ROOT, "  |  %.0f m", VerticalScale.toElevation(mc.player.getY())) + data + net;
		g.fill(2, 2, 6 + mc.font.width(text), 13, 0x80000000);
		g.text(mc.font, text, 4, 4, p != null && p.approximate ? 0xffffaa55 : 0xffd8ecff);
	}
}
