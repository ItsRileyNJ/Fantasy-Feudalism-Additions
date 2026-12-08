package com.fantasyfeudalism.additions.client.mixin;

import com.fantasyfeudalism.additions.client.ClientSetup;
import com.fantasyfeudalism.additions.lighting.LightItemFuel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resolve the extinguished model directly even when another resource pack replaces the item's overrides. */
@Mixin(ItemRenderer.class)
abstract class LightItemRendererMixin {
    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private void feudalAdditions$unlitModel(ItemStack stack, Level level, LivingEntity holder, int seed,
            CallbackInfoReturnable<BakedModel> result) {
        if (LightItemFuel.state(stack) == null || LightItemFuel.lit(stack)) return;

        var model = stack.is(Items.LANTERN) || stack.is(Items.SOUL_LANTERN)
            ? ClientSetup.UNLIT_LANTERN_MODEL : ClientSetup.UNLIT_TORCH_MODEL;
        result.setReturnValue(Minecraft.getInstance().getModelManager().getModel(model));
    }
}
