package net.minecraft.client.multiplayer;
public class ClientLevel { public Src getChunkSource() { return new Src(); } public static class Src { public boolean hasChunk(int x, int z) { return true; } } }
