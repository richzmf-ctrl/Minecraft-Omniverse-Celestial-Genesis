package com.zmftech.realitycraft;

import com.zmftech.realitycraft.core.RcConfig;

/** config/realitycraft/server.properties: rules decided by the world or server owner. */
public final class ServerConfig extends RcConfig {
	/** IANA time zone for gift locks, for example America/New_York. "system" uses the server's own zone. */
	public String giftTimeZone = "system";
	/** Month and day, MM-DD. */
	public String christmasEve = "12-24", christmasDay = "12-25";
	/** When false only the player who placed a tree (and operators) may decorate it. */
	public boolean everyoneCanDecorate = true;
	/** Wrapped presents can only be opened or broken by their owner, their recipient or an operator. */
	public boolean protectPresents = true;
	/** Lets players share their RealityCraft avatar with others on this server. */
	public boolean allowAvatars = true;
	/** Highest number of RealityCraft edits one player may send per second. */
	public int editsPerSecond = 20;

	@Override
	protected void validate() {
		editsPerSecond = Math.max(2, Math.min(100, editsPerSecond));
	}
}
