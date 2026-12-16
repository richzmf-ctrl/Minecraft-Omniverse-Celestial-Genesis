package com.zmftech.omniverse.mc;
public class Omniverse { public static class Cfg { public String graphicsPreset = System.getProperty("preset", "BALANCED"); }
	static final Cfg C = new Cfg(); public static Cfg config() { return C; } }
