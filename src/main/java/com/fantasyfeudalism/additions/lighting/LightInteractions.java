package com.fantasyfeudalism.additions.lighting;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class LightInteractions {
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        // Let the debug stick handle both forward and crouching/reverse edits itself.
        if(event.getItemStack().is(Items.DEBUG_STICK))return;
        var level = event.getLevel();
        var pos = event.getPos();
        var state = level.getBlockState(pos);
        var player = event.getEntity();
        if (player.isSpectator() || !player.mayUseItemAt(pos, event.getFace(), event.getItemStack())) return;
        if (!WeatherLighting.supported(state.getBlock())) {
            var kind = CompatibleLights.kind(state);
            if (kind != null && level.mayInteract(player, pos)) CompatibleLights.interact(event, state, kind);
            return;
        }
        boolean lantern = state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN);
        boolean oil = !player.isShiftKeyDown() && state.is(Blocks.LANTERN) && GlowOil.isOil(event.getItemStack());
        boolean relight = (WeatherLighting.torch(state)||state.is(Blocks.SOUL_TORCH)||state.is(Blocks.SOUL_WALL_TORCH)) && event.getItemStack().is(Items.FLINT_AND_STEEL);
        if (oil || (lantern && player.isShiftKeyDown()) || relight) {
            if (!level.isClientSide) {
                var server = (net.minecraft.server.level.ServerLevel) level;
                if (oil) {
                    boolean empty = LightFuel.remaining(server, pos) == 0;
                    LightFuel.refill(server, pos);
                    state=state.setValue(GlowOil.FUEL,event.getItemStack().is(com.fantasyfeudalism.additions.content.Content.GLOW_OIL.get()));
                    level.setBlockAndUpdate(pos,state);
                    if (empty) level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, true));
                    player.setItemInHand(event.getHand(), net.minecraft.world.item.ItemUtils.createFilledResult(event.getItemStack(), player, new net.minecraft.world.item.ItemStack(Items.GLASS_BOTTLE)));
                } else if (relight) {
                    LightFuel.refill(server, pos);
                    level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, true));
                } else {
                    long remaining = LightFuel.remaining(server, pos);
                    if (!LightFuel.enabled() && !state.getValue(BlockStateProperties.LIT) && remaining == 0) {
                        LightFuel.refill(server, pos);
                    }
                    if (!LightFuel.enabled() || WeatherLighting.soul(state) || remaining > 0) {
                        level.setBlockAndUpdate(pos, state.cycle(BlockStateProperties.LIT));
                    }
                }
                if (relight && !player.getAbilities().instabuild)
                    event.getItemStack().hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        }
    }
    private LightInteractions() {}
}
