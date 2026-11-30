package com.fantasyfeudalism.additions.lighting;

import com.fantasyfeudalism.additions.content.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class CompatibleLights {
    public enum Kind { LANTERN, FIRE_PIT, STANDING_TORCH, AL_TORCH }
    public static final BooleanProperty BURNING = BooleanProperty.create("feudal_burning");
    private static final String ADDITIONAL_LIGHTS = "additional_lights";
    private static final String[] PEDESTAL_FAMILIES = {"fire_pit_l", "fire_pit_s", "standing_torch_l", "standing_torch_s"};
    private static final TagKey<Item> CHARCOAL_BLOCKS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/charcoal"));
    private static final TagKey<Block> LANTERNS = TagKey.create(Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath("fantasy_feudalism_additions", "burnout_lanterns"));

    private CompatibleLights() {}

    public static boolean needsBurningProperty(Object owner) {
        String type = owner.getClass().getName();
        return type.equals("com.mcwlights.kikoz.objects.WallLantern")
            || type.equals("net.mehvahdjukaar.suppsquared.common.CrimsonLanternBlock");
    }

    static Kind kind(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = id.getPath();
        if (id.getNamespace().equals(ADDITIONAL_LIGHTS)) {
            if (pedestalKey(state) != null) return path.startsWith("fire_pit_") ? Kind.FIRE_PIT : Kind.STANDING_TORCH;
            if (litProperty(state) != null && (path.startsWith("al_torch_") || path.startsWith("al_wall_torch_"))) return Kind.AL_TORCH;
        }
        if (litProperty(state) == null) return null;
        if (id.getNamespace().equals("mcwlights") && path.endsWith("_lantern")) return Kind.LANTERN;
        if ((id.getNamespace().equals("amendments") || id.getNamespace().equals("supplementaries"))
            && !path.contains("redstone") && !path.contains("soul")
            && (path.contains("wall_lantern") || path.endsWith("_wall_lantern"))) return Kind.LANTERN;
        return state.is(LANTERNS) ? Kind.LANTERN : null;
    }

    private static BooleanProperty litProperty(BlockState state) {
        if (state.hasProperty(BlockStateProperties.LIT)) return BlockStateProperties.LIT;
        return state.hasProperty(BURNING) ? BURNING : null;
    }

    public static boolean unlit(BlockState state) {
        var lit = litProperty(state);
        return lit != null && !state.getValue(lit) && (WeatherLighting.supported(state.getBlock()) || kind(state) != null);
    }

    static boolean isPedestal(Kind kind) {
        return kind == Kind.FIRE_PIT || kind == Kind.STANDING_TORCH;
    }

    public static boolean blocksNativeIgnition(ServerLevel level, BlockPos pos, BlockState state) {
        return LightFuel.enabled() && isPedestal(kind(state)) && LightFuel.remaining(level, pos) == 0;
    }

    static boolean isLit(BlockGetter level, BlockPos pos, BlockState state, Kind kind) {
        if (isPedestal(kind)) {
            var fire = level.getBlockState(pos.above());
            return matchesFire(fire, state) && fire.getBlock().getStateDefinition().getProperty("set") instanceof BooleanProperty set
                && fire.getValue(set);
        }
        var lit = litProperty(state);
        return lit != null && state.getValue(lit);
    }

    static void discoverFireBase(ServerLevel level, BlockPos firePos, BlockState fire) {
        if (!(fire.getBlock().getStateDefinition().getProperty("set") instanceof BooleanProperty)) return;
        var id = BuiltInRegistries.BLOCK.getKey(fire.getBlock());
        if (!id.getNamespace().equals(ADDITIONAL_LIGHTS) || !id.getPath().contains("fire_for_")) return;
        var basePos = firePos.below();
        var base = level.getBlockState(basePos);
        if (matchesFire(fire, base)) {
            LightFuel.discover(level, basePos, base);
            WeatherLighting.schedule(level, basePos, base);
        }
    }

    private static String pedestalKey(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals(ADDITIONAL_LIGHTS)) return null;
        String path = id.getPath();
        for (String family : PEDESTAL_FAMILIES) {
            if (path.startsWith(family + "_")) return family;
        }
        return null;
    }

    private static boolean matchesFire(BlockState fire, BlockState base) {
        String family = pedestalKey(base);
        if (family == null) return false;
        var id = BuiltInRegistries.BLOCK.getKey(fire.getBlock());
        return id.getNamespace().equals(ADDITIONAL_LIGHTS)
            && (id.getPath().equals("fire_for_" + family) || id.getPath().equals("soul_fire_for_" + family));
    }

    static void extinguish(ServerLevel level, BlockPos pos, BlockState state, Kind kind) {
        if (isPedestal(kind)) {
            if (matchesFire(level.getBlockState(pos.above()), state)) level.removeBlock(pos.above(), false);
        } else {
            var lit = litProperty(state);
            if (lit != null) level.setBlockAndUpdate(pos, state.setValue(lit, false));
        }
    }

    private static boolean light(ServerLevel level, BlockPos pos, BlockState state, Kind kind) {
        if (isPedestal(kind)) {
            var firePos = pos.above();
            if (!level.getBlockState(firePos).isAir() || !level.getFluidState(pos).isEmpty()) return false;
            var fireType = state.getBlock().getStateDefinition().getProperty("firetype");
            boolean soul = fireType != null && state.getValue(fireType).toString().equalsIgnoreCase("soul");
            var fireId = ResourceLocation.fromNamespaceAndPath(ADDITIONAL_LIGHTS,
                (soul ? "soul_fire_for_" : "fire_for_") + pedestalKey(state));
            var fire = BuiltInRegistries.BLOCK.getOptional(fireId).map(Block::defaultBlockState).orElse(null);
            if (fire == null || !(fire.getBlock().getStateDefinition().getProperty("set") instanceof BooleanProperty set)
                || !(fire.getBlock().getStateDefinition().getProperty("summoned") instanceof BooleanProperty summoned)) return false;
            return level.setBlockAndUpdate(firePos, fire.setValue(set, true).setValue(summoned, true));
        }
        var lit = litProperty(state);
        if (lit == null || (kind == Kind.AL_TORCH && !state.getFluidState().isEmpty())) return false;
        return state.getValue(lit) || level.setBlockAndUpdate(pos, state.setValue(lit, true));
    }

    static void interact(PlayerInteractEvent.RightClickBlock event, BlockState state, Kind kind) {
        if (isPedestal(kind) && !LightFuel.enabled()) return;
        var level = event.getLevel();
        var pos = event.getPos();
        var player = event.getEntity();
        var held = event.getItemStack();
        boolean lit = isLit(level, pos, state, kind);
        boolean validFuel = acceptsFuel(kind, held);
        boolean toggle = kind == Kind.LANTERN && player.isShiftKeyDown() && !validFuel;
        boolean pedestal = isPedestal(kind);
        if (!validFuel && !toggle) {
            if (pedestal && !lit) {
                // Additional Lights otherwise creates a flame with any held item.
                event.setUseBlock(TriState.FALSE);
            }
            return;
        }
        if (pedestal && (!level.mayInteract(player, pos.above())
            || !player.mayUseItemAt(pos.above(), event.getFace(), held))) return;
        if (kind == Kind.AL_TORCH && lit) return;
        if (level instanceof ServerLevel server) {
            if (toggle) {
                if (lit) extinguish(server, pos, state, kind);
                else if ((!LightFuel.enabled() || LightFuel.remaining(server, pos) > 0) && light(server, pos, state, kind)
                    && LightFuel.remaining(server, pos) == 0) LightFuel.refill(server, pos);
            } else if (lit || light(server, pos, state, kind)) {
                LightFuel.refill(server, pos);
                if (kind == Kind.LANTERN) {
                    player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(held, player, new ItemStack(Items.GLASS_BOTTLE)));
                } else if (!player.getAbilities().instabuild) {
                    if (kind == Kind.AL_TORCH) held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
                    else held.shrink(1);
                }
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    private static boolean acceptsFuel(Kind kind, ItemStack held) {
        return switch (kind) {
            case LANTERN -> held.is(Content.KELP_OIL.get());
            case AL_TORCH -> held.is(Items.FLINT_AND_STEEL);
            case STANDING_TORCH -> held.is(Items.COAL) || held.is(Items.CHARCOAL);
            case FIRE_PIT -> held.is(Items.COAL_BLOCK) || isCharcoalBlock(held);
        };
    }

    private static boolean isCharcoalBlock(ItemStack held) {
        if (held.is(CHARCOAL_BLOCKS)) return true;
        if (!(held.getItem() instanceof BlockItem)) return false;
        String name = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
        return name.equals("charcoal_block") || name.equals("block_of_charcoal");
    }
}
