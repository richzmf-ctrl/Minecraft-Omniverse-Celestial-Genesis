package com.zmftech.realitycraft.core.show;

import java.util.Random;

/** Dialogue. {a} is the speaker's subject, {b} a second name. */
final class Lines {
	private Lines() {
	}

	static String say(Random r, String... all) {
		return all[r.nextInt(all.length)];
	}

	static String fill(String s, String a, String b) {
		return s.replace("{a}", a).replace("{b}", b);
	}

	static String chat(Guest g, int feel, Random r) {
		if (feel < -30) return say(r, "I'm kind of in the middle of something.", "We don't really need to do small talk, do we?", "Sure. Fine. Hi.");
		return switch (g.type) {
		case MASTERMIND -> say(r, "I counted the spoons this morning. Eleven. Somebody is hiding one, and that tells me something.", "Everybody thinks the game happens in the bedrooms. It happens at breakfast.");
		case COMP_BEAST -> say(r, "I did two hundred push-ups before you woke up. Want in tomorrow?", "I miss my gym more than I miss my phone. Is that sad?");
		case SOCIALITE -> say(r, "Okay, tell me everything. Who snores?", "I baked cookies for the whole house. Well. Most of the house.");
		case LOYALIST -> say(r, "You know what I like about you? You say good morning like you mean it.", "My mom told me: pick your people and stick with them.");
		case WILDCARD -> say(r, "I flipped a coin about who to trust today. Congratulations!", "What if we all switched beds tonight and nobody mentioned it?");
		case FLOATER -> say(r, "I just go where the snacks are, honestly.", "I hear a lot, because nobody notices me on the sofa.");
		case VILLAIN -> say(r, "Everyone here is so nice. It's exhausting.", "I'm not here for friends. You're all right, though.");
		case UNDERDOG -> say(r, "I still can't believe they let me in here.", "People keep forgetting I'm playing. That's fine by me.");
		};
	}

	static String diary(Guest g, String topic, String a, String b, Random r) {
		String s = switch (topic) {
		case "hoh" -> switch (g.type) {
			case MASTERMIND -> "Power is loud. I plan to use mine very quietly.";
			case COMP_BEAST -> "That's what I came here to do! Win!";
			case VILLAIN -> "They all clapped. Half of them were clapping with their teeth together.";
			case UNDERDOG -> "Me! In charge! Somebody call my family.";
			default -> say(r, "I finally get my own room. And a target on my back.", "Now everybody wants to be my best friend. Funny how that works.");
			};
		case "nominate" -> say(r, "{a} and {b} are going up. One of them is the real target, and I bet they both know who.", "I don't love putting {a} up. I'd love it less if {a} put me up.", "{a} plays too well and {b} plays too close. Sorry, not sorry.");
		case "nominated" -> say(r, "I'm on the block. I need that veto like I need air.", "So that's how {a} feels. Good to know.", "I'm not packing. Not yet.");
		case "veto" -> say(r, "I have the veto. For one night, I decide.", "This thing around my neck is the best jewellery I've ever owned.");
		case "evicted" -> say(r, "I'd do it all again. Maybe with one less promise.", "They got me before I got them. That's the game.", "{a}, I hope it was worth it.");
		case "winner" -> say(r, "I won. I actually won. I'm going to need to sit down.", "Every sleepless night, every whisper. Worth it.");
		default -> say(r, "It's quiet in here today. I don't trust quiet.", "{a} is up to something. I can smell it.", "I like {a}. I just don't know if I can afford to.");
		};
		return fill(s, a, b);
	}

	static String plea(Guest g, Random r) {
		return switch (g.type) {
		case MASTERMIND -> "You know what I can do. Keep me, and I'll do it for you.";
		case COMP_BEAST -> "I win things. Better to have me next to you than across from you.";
		case SOCIALITE -> "I love every one of you. Please keep me so I can keep saying it.";
		case LOYALIST -> "I've never broken my word in this house. Ask anyone.";
		case WILDCARD -> "Keep me and I promise it won't be boring!";
		case FLOATER -> "I'm not coming after anybody. You know that.";
		case VILLAIN -> "You can vote out the one you can see, or keep the one you can't.";
		case UNDERDOG -> "All I'm asking for is one more week.";
		};
	}
}
