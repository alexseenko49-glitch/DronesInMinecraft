package com.drones.dronesinminecraft.registry;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.item.DroneItem;
import com.drones.dronesinminecraft.item.DroneRemoteItem;
import com.drones.dronesinminecraft.item.PvoItem;
import com.drones.dronesinminecraft.item.ShahedItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

import java.util.function.Function;

public final class ModItems {
	public static final Item DRONE = register("drone", DroneItem::new, new Item.Settings().maxCount(16));
	public static final Item DRONE_REMOTE = register("drone_remote", DroneRemoteItem::new, new Item.Settings().maxCount(1));
	public static final Item SHAHED = register("shahed", ShahedItem::new, new Item.Settings().maxCount(4));
	public static final Item PVO = register("pvo", PvoItem::new, new Item.Settings().maxCount(1));

	private ModItems() {
	}

	private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(DronesInMinecraft.MOD_ID, name));
		// 1.21.2+: the settings must know the registry key before the item is constructed.
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	public static void init() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
			entries.add(DRONE);
			entries.add(DRONE_REMOTE);
			entries.add(SHAHED);
			entries.add(PVO);
		});
	}
}
