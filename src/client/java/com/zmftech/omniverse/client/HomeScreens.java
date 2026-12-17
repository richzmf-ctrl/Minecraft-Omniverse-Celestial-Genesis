package com.zmftech.omniverse.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.zmftech.omniverse.core.home.HomeRegistry;
import com.zmftech.omniverse.mc.HomeService;
import com.zmftech.omniverse.mc.HumanService;

/** Earth Property Deed: claim a home, go home, household, rooms. */
final class DeedScreen extends OmniScreen {
	private HomeRegistry.Home home;

	DeedScreen() {
		super("EARTH PROPERTY DEED");
		load();
	}

	void load() {
		Srv.call(p -> HomeService.registry().get(p.getUUID().toString()), h -> {
			home = h;
			refresh();
		});
	}

	@Override
	protected void init() {
		int y = 110;
		btn(home == null ? "Claim this place as my home" : "Move my home here", 10, y, 200, () -> Srv.run(p -> {
			HomeService.claim(p);
			net.minecraft.client.Minecraft.getInstance().execute(this::load);
		}));
		btn("Go home", 214, y, 100, () -> {
			Srv.run(HomeService::goHome);
			onClose();
		});
		y += 24;
		btn("Invite nearest AI human to household", 10, y, 240, () -> Srv.run(p -> {
			HomeService.inviteNearest(p);
			net.minecraft.client.Minecraft.getInstance().execute(this::load);
		}));
		btn("Create fictional family (3)", 254, y, 180, () -> Srv.run(p -> {
			HumanService.household(p, 3);
			net.minecraft.client.Minecraft.getInstance().execute(this::load);
		}));
		y += 24;
		int x = 10;
		for (String room : new String[] {"Bedroom", "Kitchen", "Living room", "Witchcraft room", "Greenhouse", "Backyard garden"}) {
			btn("Name: " + room, x, y, 130, () -> Srv.run(p -> {
				HomeService.nameRoom(p, room);
				net.minecraft.client.Minecraft.getInstance().execute(this::load);
			}));
			x += 134;
			if (x > this.width - 140) {
				x = 10;
				y += 22;
			}
		}
		closeButton();
	}

	@Override
	protected void body(GuiGraphicsExtractor g) {
		int y = 26;
		if (home == null) {
			g.text(this.font, "You have no home yet. Stand inside the house you want (any generated building) and claim it.", 10, y, 0xffe0e0e0);
			g.text(this.font, "Interiors are procedural; they don't reproduce real private homes.", 10, y + 12, 0xff909090);
			return;
		}
		String[] l = {"Home: " + home.address + "  (block " + home.x + " " + home.y + " " + home.z + ")", "Household: " + home.household.size() + " AI people",
				"Rooms: " + (home.rooms.isEmpty() ? "(none named yet - stand in a room and press a Name button)" : String.join("; ", home.rooms)),
				"Everything you build or change here is saved with the world and survives unloading and restarts."};
		for (String s : l) {
			line(g, s, 10, y, 0xffe0e0e0);
			y += 12;
		}
	}
}
