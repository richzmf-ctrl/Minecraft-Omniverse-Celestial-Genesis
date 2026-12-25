package com.zmftech.realitycraft.client.render;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.resources.Identifier;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.core.MeshData;
import com.zmftech.realitycraft.core.OrnamentKind;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;

/** Builds the decoration meshes of one tree. Rebuilt only when the decorations or the level of detail change. */
final class TreeMeshes {
	record Batch(Identifier texture, MeshData mesh) {
	}

	record Label(float x, float y, float z, float yaw, String text) {
	}

	final List<Batch> batches = new ArrayList<>();
	final List<Label> labels = new ArrayList<>();
	/** x, y, z per bulb. */
	final float[] bulbs;
	final int revision, lod, ornaments;
	private static final Map<String, MeshData> FOLIAGE = new HashMap<>();

	static Identifier tex(String path) {
		return RealityCraft.id("textures/" + path + ".png");
	}

	static MeshData foliage(TreeShape.Variety v, TreeShape.Size s, int lod) {
		return FOLIAGE.computeIfAbsent(v + "/" + s + "/" + lod, k -> TreeShape.foliage(v, s, lod));
	}

	static void clear() {
		FOLIAGE.clear();
	}

	TreeMeshes(TreeDecor d, TreeShape.Variety v, TreeShape.Size size, int revision, int lod) {
		this.revision = revision;
		this.lod = lod;
		this.ornaments = d.ornaments.size();
		Map<Identifier, MeshData> by = new java.util.LinkedHashMap<>();
		TreeShape.Point[] pts = TreeShape.points(size);
		float unit = size == TreeShape.Size.TABLETOP ? .022f : size == TreeShape.Size.SMALL ? .042f : size == TreeShape.Size.MEDIUM ? .058f : size == TreeShape.Size.LARGE ? .078f : .11f;
		for (Map.Entry<Integer, TreeDecor.Ornament> e : d.ornaments.entrySet()) {
			TreeShape.Point p = pts[e.getKey()];
			TreeDecor.Ornament o = e.getValue();
			OrnamentKind k = o.kind();
			float r = unit * (.7f + .15f * o.scale()), y = p.y() + o.lift() * unit * .6f - r, x = p.x() * v.width, z = p.z() * v.width;
			if (k.round) {
				String t = k == OrnamentKind.PRIDE ? "tree/bauble_pride" : k == OrnamentKind.GLITTER_BAUBLE ? "tree/bauble_glitter" : "tree/bauble";
				ball(by.computeIfAbsent(tex(t), q -> new MeshData()), x, y, z, r, k.color, e.getKey(), p.yaw());
				// brass cap
				ball(by.computeIfAbsent(tex("tree/bauble"), q -> new MeshData()), x, y + r * 1.02f, z, r * .22f, 0xB58E45, e.getKey(), p.yaw());
			} else {
				Identifier t = k == OrnamentKind.CUSTOM ? CustomOrnaments.texture(o.name()) : tex("item/" + k.id());
				float a = p.yaw() + (o.turn() * (float) Math.PI / 8);
				sprite(by.computeIfAbsent(t, q -> new MeshData()), x + (float) Math.sin(p.yaw()) * r * .4f, y - r * .3f, z + (float) Math.cos(p.yaw()) * r * .4f, r * 1.55f, a, e.getKey());
				if (k == OrnamentKind.NAME && !o.name().isEmpty()) labels.add(new Label(x + (float) Math.sin(a) * (r * .55f), y - r * .3f, z + (float) Math.cos(a) * (r * .55f), a, o.name()));
			}
		}
		garland(d, v, size, by, unit);
		if (d.ribbon != TreeDecor.Ribbon.NONE) {
			String t = switch (d.ribbon) {
			case GOLD -> "block/ribbon_1";
			case WHITE -> "block/ribbon_2";
			case BLUE -> "block/ribbon_3";
			case PLAID -> "block/plaid_red";
			default -> "block/ribbon_0";
			};
			strip(by.computeIfAbsent(tex(t), q -> new MeshData()), size, v.width, -turns(size) * .55f, .35f, unit * 1.5f, 1.05f);
		}
		if (d.skirt != TreeDecor.Skirt.NONE) skirt(d, size, by);
		if (d.topper != TreeDecor.Topper.NONE) {
			String t = switch (d.topper) {
			case SILVER_STAR -> "item/topper_silver_star";
			case ANGEL -> "item/topper_angel";
			case RED_BOW -> "item/ornament_red_bow";
			case SNOWFLAKE -> "item/ornament_snowflake";
			default -> "item/topper_gold_star";
			};
			MeshData m = by.computeIfAbsent(tex(t), q -> new MeshData());
			float r = unit * 2.6f;
			for (int i = 0; i < 2; i++) sprite(m, 0, size.height + r * .55f, 0, r, i * 1.5708f, -1);
		}
		by.forEach((t, m) -> batches.add(new Batch(t, m)));

		int n = d.lights == 0 ? 0 : switch (size) {
		case TABLETOP -> 40;
		case SMALL -> 70;
		case MEDIUM -> 130;
		case LARGE -> 240;
		case EXTRA_LARGE -> 420;
		};
		if (lod == 2) n /= 3;
		else if (lod == 1) n = n * 2 / 3;
		bulbs = new float[n * 3];
		float[] o = new float[4];
		for (int i = 0; i < n; i++) {
			// equal spacing over the cone's surface
			float f = 1 - (float) Math.sqrt(1 - (i + .5f) / n * .99f);
			TreeShape.spiral(size, v.width, turns(size) * 1.6f, .1f, f, .9f + .12f * ((i * 37 % 11) / 10f), o);
			bulbs[i * 3] = o[0];
			bulbs[i * 3 + 1] = o[1] + unit * (((i * 13) % 7) / 7f - .5f);
			bulbs[i * 3 + 2] = o[2];
		}
	}

	private static float turns(TreeShape.Size s) {
		return switch (s) {
		case TABLETOP -> 3.5f;
		case SMALL -> 4.5f;
		case MEDIUM -> 5.5f;
		case LARGE -> 7f;
		case EXTRA_LARGE -> 9f;
		};
	}

	private void ball(MeshData m, float x, float y, float z, float r, int color, int slot, float yaw) {
		int rings = lod == 0 ? 6 : lod == 1 ? 4 : 3, seg = lod == 0 ? 10 : lod == 1 ? 7 : 5, v0 = m.verts;
		for (int i = 0; i <= rings; i++) for (int j = 0; j <= seg; j++) {
			float t = (float) Math.PI * i / rings, a = yaw + (float) (2 * Math.PI) * (j / (float) seg - .5f), s = (float) Math.sin(t);
			float nx = (float) Math.sin(a) * s, ny = (float) Math.cos(t), nz = (float) Math.cos(a) * s;
			// the painted highlights face outwards, away from the trunk
			int id = m.vertex(x + nx * r, y + ny * r, z + nz * r, .02f + .96f * j / seg, .02f + .96f * i / rings, slot & 127, 0, 1 - .006f);
			m.nrm[id * 3] = nx;
			m.nrm[id * 3 + 1] = ny;
			m.nrm[id * 3 + 2] = nz;
			m.tint[id] = color;
		}
		for (int i = 0; i < rings; i++) for (int j = 0; j < seg; j++) {
			int a = v0 + i * (seg + 1) + j;
			m.quad(a, a + seg + 1, a + seg + 2, a + 1);
		}
	}

	private void sprite(MeshData m, float x, float y, float z, float r, float yaw, int slot) {
		float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
		float w = slot < 0 ? 1 : 1 - .008f;
		int[] id = new int[4];
		float[][] q = {{-1, 1, 0, 0}, {-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}};
		for (int i = 0; i < 4; i++) {
			id[i] = m.vertex(x + c * q[i][0] * r, y + q[i][1] * r, z - s * q[i][0] * r, q[i][2], q[i][3], Math.max(0, slot) & 127, 0, w);
			m.nrm[id[i] * 3] = s * .5f;
			m.nrm[id[i] * 3 + 1] = .85f;
			m.nrm[id[i] * 3 + 2] = c * .5f;
		}
		m.normalize(id[0], id[3] + 1);
		m.quad(id[0], id[1], id[2], id[3]);
	}

	private void garland(TreeDecor d, TreeShape.Variety v, TreeShape.Size size, Map<Identifier, MeshData> by, float unit) {
		if (d.garland == TreeDecor.Garland.NONE) return;
		if (d.garland == TreeDecor.Garland.PINE) {
			strip(by.computeIfAbsent(tex("block/garland"), q -> new MeshData()), size, v.width, turns(size) * .8f, 0, unit * 4f, 1.03f);
			return;
		}
		String t = switch (d.garland) {
		case RED_BEADS -> "block/paint_red";
		case SILVER_TINSEL -> "block/silver";
		case POPCORN -> "block/icing";
		default -> "block/gold";
		};
		MeshData m = by.computeIfAbsent(tex(t), q -> new MeshData());
		int n = (int) (turns(size) * (lod == 0 ? 46 : lod == 1 ? 26 : 14));
		float[] o = new float[4];
		boolean tinsel = d.garland == TreeDecor.Garland.SILVER_TINSEL;
		for (int i = 0; i < n; i++) {
			TreeShape.spiral(size, v.width, turns(size) * .8f, 0, (i + .5f) / n, 1.02f, o);
			// each loop hangs between branches
			float y = o[1] - Math.abs((float) Math.sin(o[3] * 3.5f)) * unit * 1.1f, r = unit * (tinsel ? .5f : .26f);
			for (int k = 0; k < (tinsel ? 3 : 2); k++) sprite4(m, o[0], y, o[2], r, o[3] + k * 1.2f + i * .7f, tinsel);
		}
	}

	/** Small bead (diamond shape) or tinsel sparkle. */
	private void sprite4(MeshData m, float x, float y, float z, float r, float yaw, boolean flat) {
		float c = (float) Math.cos(yaw) * r, s = (float) Math.sin(yaw) * r, h = flat ? r * .7f : r;
		int a = m.vertex(x, y + h, z, .3f, .3f, 0, 0, 1);
		m.vertex(x - c, y, z + s, .4f, .5f, 0, 0, 1);
		m.vertex(x, y - h, z, .5f, .4f, 0, 0, 1);
		m.vertex(x + c, y, z - s, .5f, .6f, 0, 0, 1);
		for (int i = 0; i < 4; i++) {
			m.nrm[(a + i) * 3] = s / r * .6f;
			m.nrm[(a + i) * 3 + 1] = i == 2 ? .2f : .9f;
			m.nrm[(a + i) * 3 + 2] = c / r * .6f;
		}
		m.normalize(a, a + 4);
		m.quad(a, a + 1, a + 2, a + 3);
	}

	private void strip(MeshData m, TreeShape.Size size, float width, float turns, float phase, float h, float out) {
		int n = (int) (Math.abs(turns) * (lod == 0 ? 22 : 13)), prev = -1;
		float[] o = new float[4];
		for (int i = 0; i <= n; i++) {
			TreeShape.spiral(size, width, turns, phase, i / (float) n, out, o);
			float y = o[1] - Math.abs((float) Math.sin(o[3] * 2.5f)) * h * .4f, u = (i % 8) / 8f;
			int a = m.vertex(o[0], y + h * .5f, o[2], u, 0, 0, 0, 1), b = m.vertex(o[0] * 1.02f, y - h * .5f, o[2] * 1.02f, u, 1, 0, 0, 1);
			for (int k : new int[]{a, b}) {
				m.nrm[k * 3] = (float) Math.sin(o[3]) * .7f;
				m.nrm[k * 3 + 1] = .7f;
				m.nrm[k * 3 + 2] = (float) Math.cos(o[3]) * .7f;
			}
			// u wraps every eight segments, so start a new pair there
			if (prev >= 0) m.quad(prev, prev + 1, b, a);
			prev = a;
			if (i % 8 == 7 && i < n) {
				TreeShape.spiral(size, width, turns, phase, (i + 1) / (float) n, out, o);
				float y2 = o[1] - Math.abs((float) Math.sin(o[3] * 2.5f)) * h * .4f;
				int c = m.vertex(o[0], y2 + h * .5f, o[2], 1, 0, 0, 0, 1), e = m.vertex(o[0] * 1.02f, y2 - h * .5f, o[2] * 1.02f, 1, 1, 0, 0, 1);
				System.arraycopy(m.nrm, a * 3, m.nrm, c * 3, 3);
				System.arraycopy(m.nrm, a * 3, m.nrm, e * 3, 3);
				m.quad(a, b, e, c);
				prev = -1;
			}
		}
	}

	private void skirt(TreeDecor d, TreeShape.Size size, Map<Identifier, MeshData> by) {
		String t = switch (d.skirt) {
		case WHITE_FUR -> "block/white_fur";
		case PLAID -> "block/plaid_red";
		case GREEN -> "block/green_velvet";
		default -> "block/red_velvet";
		};
		float r = size.radius * .82f;
		disc(by.computeIfAbsent(tex(t), q -> new MeshData()), r, .035f, size.height * .03f + .03f);
		disc(by.computeIfAbsent(tex("block/white_fur"), q -> new MeshData()), r * 1.06f, .02f, .024f);
	}

	private void disc(MeshData m, float r, float edge, float mid) {
		int n = lod == 0 ? 24 : 14, v0 = m.verts;
		for (int i = 0; i <= n; i++) {
			float a = (float) (2 * Math.PI * i / n), s = (float) Math.sin(a), c = (float) Math.cos(a), wave = 1 + .03f * (float) Math.sin(a * 9);
			int p = m.vertex(s * r * .08f, mid, c * r * .08f, .5f + s * .04f, .5f + c * .04f, 0, 0, 1), q = m.vertex(s * r * wave, edge, c * r * wave, .5f + s * .48f, .5f + c * .48f, 0, 0, 1);
			for (int k : new int[]{p, q}) {
				m.nrm[k * 3] = s * .25f * (float) Math.sin(a * 9);
				m.nrm[k * 3 + 1] = 1;
				m.nrm[k * 3 + 2] = c * .25f * (float) Math.sin(a * 9);
			}
		}
		m.normalize(v0, m.verts);
		for (int i = 0; i < n; i++) m.quad(v0 + i * 2, v0 + i * 2 + 1, v0 + i * 2 + 3, v0 + i * 2 + 2);
	}

	static Identifier treeTexture(TreeShape.Variety v) {
		return tex("tree/" + v.name().toLowerCase(Locale.ROOT));
	}
}
