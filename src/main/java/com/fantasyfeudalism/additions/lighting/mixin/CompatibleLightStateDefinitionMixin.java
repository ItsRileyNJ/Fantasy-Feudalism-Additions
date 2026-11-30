package com.fantasyfeudalism.additions.lighting.mixin;

import com.fantasyfeudalism.additions.lighting.CompatibleLights;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StateDefinition.Builder.class)
abstract class CompatibleLightStateDefinitionMixin<O, S extends StateHolder<O, S>> {
    @Shadow @Final private O owner;
    @Shadow @Final private Map<String, Property<?>> properties;

    @Inject(method = "create", at = @At("HEAD"))
    private void feudalAdditions$addOptionalBurningState(Function<O, S> defaults, StateDefinition.Factory<O, S> factory,
            CallbackInfoReturnable<StateDefinition<O, S>> callback) {
        if (CompatibleLights.needsBurningProperty(owner) && !properties.containsKey("lit")) {
            properties.put(CompatibleLights.BURNING.getName(), CompatibleLights.BURNING);
        }
    }
}
