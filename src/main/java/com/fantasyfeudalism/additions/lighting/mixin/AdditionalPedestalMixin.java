package com.fantasyfeudalism.additions.lighting.mixin;

import com.fantasyfeudalism.additions.lighting.CompatibleLights;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.mgen256.al.blocks.Pedestal", remap = false)
abstract class AdditionalPedestalMixin {
    @Inject(method = "setFire", at = @At("HEAD"), cancellable = true, require = 0)
    private void feudalAdditions$requireFuel(Level level, BlockPos pos, BlockState state, boolean summoned,
            CallbackInfoReturnable<Boolean> result) {
        if (level instanceof ServerLevel server && CompatibleLights.blocksNativeIgnition(server, pos, state)) {
            result.setReturnValue(false);
        }
    }
}
