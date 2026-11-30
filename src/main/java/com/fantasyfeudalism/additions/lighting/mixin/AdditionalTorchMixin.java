package com.fantasyfeudalism.additions.lighting.mixin;

import com.fantasyfeudalism.additions.lighting.CompatibleLights;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"com.mgen256.al.blocks.ALTorch", "com.mgen256.al.blocks.ALTorch_Wall"}, remap = false)
abstract class AdditionalTorchMixin extends Block {
    protected AdditionalTorchMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void feudalAdditions$defaultToDryTorch(CallbackInfo callback) {
        // Additional Lights rebuilds its defaults after the vanilla torch constructor.
        var state = defaultBlockState();
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            registerDefaultState(state.setValue(BlockStateProperties.WATERLOGGED, false));
        }
    }

    @Inject(method = "animateTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void feudalAdditions$noBurnedOutFlame(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        if (CompatibleLights.unlit(state)) callback.cancel();
    }

    @Inject(method = "getLightEmission", at = @At("HEAD"), cancellable = true, require = 0)
    private void feudalAdditions$noBurnedOutLight(BlockState state, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Integer> callback) {
        if (CompatibleLights.unlit(state)) callback.setReturnValue(0);
    }
}
