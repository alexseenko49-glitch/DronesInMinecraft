package com.drones.dronesinminecraft.client.radar;

import com.drones.dronesinminecraft.radar.RadarContact;
import com.drones.dronesinminecraft.radar.RadarContactsPayload;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Latest radar contacts per radar screen entity (network id), as sent by the server. */
public final class RadarContactStore {
	/** A snapshot older than this many client ticks is treated as "no signal". */
	public static final long STALE_TICKS = 60;

	public record Snapshot(boolean linked, List<RadarContact> contacts, long receivedTime) {
	}

	private static final Map<Integer, Snapshot> SNAPSHOTS = new HashMap<>();

	private RadarContactStore() {
	}

	public static void put(RadarContactsPayload payload, long time) {
		SNAPSHOTS.put(payload.screenId(), new Snapshot(payload.linked(), payload.contacts(), time));
	}

	@Nullable
	public static Snapshot get(int screenId) {
		return SNAPSHOTS.get(screenId);
	}

	public static void clear() {
		SNAPSHOTS.clear();
	}
}
