package com.drones.dronesinminecraft.radar;

/**
 * One radar blip: position relative to the radar block (blocks; dx = east, dz = south, dy = up) and a
 * {@link Type} id.
 */
public record RadarContact(float dx, float dy, float dz, byte type) {
	public static final byte SHAHED = 0;
	public static final byte AUTONOMOUS = 1;
	public static final byte DRONE = 2;
	public static final byte PLANE = 3;
	public static final byte MISSILE = 4;
	public static final byte UNKNOWN = -1;

	/** ARGB colour used for the blip of a type. */
	public static int color(byte type) {
		return switch (type) {
			case SHAHED -> 0xFFFF3030;
			case AUTONOMOUS -> 0xFF3C78FF;
			case DRONE -> 0xFFFFE030;
			case PLANE -> 0xFFFFFFFF;
			case MISSILE -> 0xFFFF8C1A;
			default -> 0xFF9A9A9A;
		};
	}

	/** Maps an entity type id path (namespace {@code dronesinminecraft}) to a contact type, or {@link #UNKNOWN}. */
	public static byte typeOfPath(String path) {
		return switch (path) {
			case "shahed" -> SHAHED;
			case "autonomous_shahed" -> AUTONOMOUS;
			case "drone" -> DRONE;
			case "palyanyk_2" -> PLANE;
			case "palianytsia" -> MISSILE;
			default -> UNKNOWN;
		};
	}
}
