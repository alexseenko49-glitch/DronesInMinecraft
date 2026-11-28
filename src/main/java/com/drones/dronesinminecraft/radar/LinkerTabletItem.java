package com.drones.dronesinminecraft.radar;

import com.drones.dronesinminecraft.registry.ModRadar;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.function.Consumer;

/**
 * Linker tablet: right-click a radar block to remember it, then right-click a radar screen to connect the
 * screen to that radar (handled in {@link RadarScreenEntity#interact}).
 */
public class LinkerTabletItem extends Item {
	public LinkerTabletItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		World world = context.getWorld();
		BlockPos pos = context.getBlockPos();
		if (!world.getBlockState(pos).isOf(ModRadar.RADAR_BLOCK)) {
			return ActionResult.PASS;
		}
		PlayerEntity player = context.getPlayer();
		if (!world.isClient()) {
			context.getStack().set(ModRadar.RADAR_LINK, new RadarLink(pos.toImmutable(), world.getRegistryKey().getValue()));
			if (player != null) {
				player.sendMessage(Text.translatable("message.dronesinminecraft.radar_saved", pos.getX(), pos.getY(), pos.getZ())
					.formatted(Formatting.GREEN), true);
			}
			world.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), net.minecraft.sound.SoundCategory.BLOCKS, 0.8F, 1.0F);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendTooltip(ItemStack stack, TooltipContext context, TooltipDisplayComponent displayComponent,
							  Consumer<Text> textConsumer, TooltipType type) {
		RadarLink link = stack.get(ModRadar.RADAR_LINK);
		if (link != null) {
			BlockPos pos = link.pos();
			textConsumer.accept(Text.translatable("tooltip.dronesinminecraft.radar_linked", pos.getX(), pos.getY(), pos.getZ())
				.formatted(Formatting.GREEN));
		} else {
			textConsumer.accept(Text.translatable("tooltip.dronesinminecraft.radar_not_linked").formatted(Formatting.GRAY));
		}
		textConsumer.accept(Text.translatable("tooltip.dronesinminecraft.linker_hint").formatted(Formatting.DARK_GRAY));
	}
}
