package com.drones.dronesinminecraft.registry;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.radar.LinkerTabletItem;
import com.drones.dronesinminecraft.radar.RadarBlock;
import com.drones.dronesinminecraft.radar.RadarBlockEntity;
import com.drones.dronesinminecraft.radar.RadarContactsPayload;
import com.drones.dronesinminecraft.radar.RadarLink;
import com.drones.dronesinminecraft.radar.RadarScreenEntity;
import com.drones.dronesinminecraft.radar.RadarScreenItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.ComponentType;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import java.util.function.Function;

/**
 * Everything of the radar feature: radar block (+ block entity), radar screen entity (+ item),
 * linker tablet (+ data component) and the S2C contacts payload.
 */
public final class ModRadar {
	public static final Block RADAR_BLOCK = Registry.register(Registries.BLOCK, id("radar"),
		new RadarBlock(AbstractBlock.Settings.create()
			.registryKey(RegistryKey.of(RegistryKeys.BLOCK, id("radar")))
			.strength(3.0F, 6.0F)
			.sounds(BlockSoundGroup.METAL)
			.nonOpaque()));

	public static final BlockEntityType<RadarBlockEntity> RADAR_BLOCK_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, id("radar"),
		FabricBlockEntityTypeBuilder.create(RadarBlockEntity::new, RADAR_BLOCK).build());

	public static final Item RADAR_ITEM = registerItem("radar",
		settings -> new BlockItem(RADAR_BLOCK, settings.useBlockPrefixedTranslationKey()), new Item.Settings());
	public static final Item RADAR_SCREEN_ITEM = registerItem("radar_screen", RadarScreenItem::new, new Item.Settings().maxCount(16));
	public static final Item LINKER_TABLET = registerItem("linker_tablet", LinkerTabletItem::new, new Item.Settings().maxCount(1));

	/** Radar position stored on a linker tablet. */
	public static final ComponentType<RadarLink> RADAR_LINK = Registry.register(Registries.DATA_COMPONENT_TYPE, id("radar_link"),
		ComponentType.<RadarLink>builder().codec(RadarLink.CODEC).packetCodec(RadarLink.PACKET_CODEC).build());

	/** 2.5 x 2.5 blocks (display 2.5 x 2 on a stand). */
	public static final EntityType<RadarScreenEntity> RADAR_SCREEN = registerEntity("radar_screen",
		EntityType.Builder.<RadarScreenEntity>create(RadarScreenEntity::new, SpawnGroup.MISC)
			.dimensions(2.5F, 2.5F)
			.eyeHeight(1.5F)
			.maxTrackingRange(10)
			.trackingTickInterval(10));

	private ModRadar() {
	}

	private static Identifier id(String name) {
		return Identifier.of(DronesInMinecraft.MOD_ID, name);
	}

	private static Item registerItem(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id(name));
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	private static <T extends net.minecraft.entity.Entity> EntityType<T> registerEntity(String name, EntityType.Builder<T> builder) {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id(name));
		return Registry.register(Registries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
		PayloadTypeRegistry.playS2C().register(RadarContactsPayload.ID, RadarContactsPayload.CODEC);
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
			entries.add(RADAR_ITEM);
			entries.add(RADAR_SCREEN_ITEM);
			entries.add(LINKER_TABLET);
		});
	}
}
