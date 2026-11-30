package com.fantasyfeudalism.additions.gametest;

import com.fantasyfeudalism.additions.FeudalAdditions;
import com.fantasyfeudalism.additions.content.Content;
import com.fantasyfeudalism.additions.lighting.LightFuel;
import com.fantasyfeudalism.additions.lighting.LightInteractions;
import com.fantasyfeudalism.additions.lighting.LightItemFuel;
import com.fantasyfeudalism.additions.lighting.WeatherLighting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(FeudalAdditions.ID)
@PrefixGameTestTemplate(false)
public final class OptionalLightTests {
    @GameTest(template = "empty")
    public static void optional_lanterns_burn_out_and_accept_oil(GameTestHelper helper) {
        var lights = new ArrayList<Block>();
        if (ModList.get().isLoaded("mcwlights")) {
            lights.add(block(helper, "mcwlights:bell_lantern"));
            lights.add(block(helper, "mcwlights:bell_wall_lantern"));
        }
        if (ModList.get().isLoaded("suppsquared")) {
            lights.add(block(helper, "suppsquared:copper_lantern"));
            lights.add(block(helper, "suppsquared:crimson_lantern"));
        }
        if (ModList.get().isLoaded("amendments")) {
            var wall = BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(entry -> entry.getKey().location().getNamespace().equals("amendments"))
                .filter(entry -> entry.getKey().location().getPath().contains("wall_lantern"))
                .filter(entry -> !entry.getKey().location().getPath().contains("soul"))
                .filter(entry -> !entry.getKey().location().getPath().contains("redstone"))
                .map(java.util.Map.Entry::getValue).findFirst().orElse(null);
            helper.assertTrue(wall != null, "Amendments has a regular wall lantern");
            lights.add(wall);
        }
        if (lights.isEmpty()) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var positions = new ArrayList<BlockPos>();
        for (int i = 0; i < lights.size(); i++) {
            var pos = helper.absolutePos(new BlockPos(2 + (i % 3) * 2, 2, 2 + (i / 3) * 3));
            support(helper, pos);
            var state = lights.get(i).defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            interact(helper, pos, new ItemStack(Content.KELP_OIL.get()));
            helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) > 0,
                "Fueled lantern emits light: " + BuiltInRegistries.BLOCK.getKey(lights.get(i)));
            helper.assertTrue(LightFuel.remaining(level, pos) == LightFuel.capacity(Blocks.LANTERN.defaultBlockState()), "Lantern starts with a full fuel budget");
            assertLanternWeather(helper, level.getBlockState(pos));
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(pos, lights.get(i)), "A modded lantern schedules its weather check");
            LightFuel.setRemaining(level, pos, 20);
            positions.add(pos);
        }
        helper.runAfterDelay(25, () -> {
            for (int i = 0; i < positions.size(); i++) {
                var pos = positions.get(i);
                var state = level.getBlockState(pos);
                helper.assertTrue(state.is(lights.get(i)) && state.getLightEmission(level, pos) == 0, "Burnout keeps the fixture and extinguishes its light");
                var event = interact(helper, pos, new ItemStack(Content.KELP_OIL.get()));
                helper.assertTrue(event.isCanceled() && event.getEntity().getMainHandItem().is(Items.GLASS_BOTTLE), "Kelp Oil relights and returns its bottle");
                helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) > 0, "Refueled lantern lights up again");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void additional_lights_use_their_assigned_fuels_and_durations(GameTestHelper helper) {
        if (!ModList.get().isLoaded("additional_lights")) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var blocks = List.of(block(helper, "additional_lights:fire_pit_s_cobblestone"),
            block(helper, "additional_lights:standing_torch_l_cobblestone"),
            block(helper, "additional_lights:al_torch_oak_planks"),
            block(helper, "additional_lights:al_wall_torch_oak_planks"));
        var fuels = List.of(Items.COAL_BLOCK, Items.CHARCOAL, Items.FLINT_AND_STEEL, Items.FLINT_AND_STEEL);
        var positions = new ArrayList<BlockPos>();
        for (int i = 0; i < blocks.size(); i++) {
            var pos = helper.absolutePos(new BlockPos(2 + (i % 3) * 2, 2, 2 + (i / 3) * 3));
            support(helper, pos);
            level.setBlockAndUpdate(pos, blocks.get(i).defaultBlockState());
            long expected = switch (i) {
                case 0 -> 38L * 24000;
                case 1 -> LightFuel.capacity(Blocks.LANTERN.defaultBlockState());
                default -> LightFuel.capacity(Blocks.TORCH.defaultBlockState());
            };

            if (i < 2) {
                helper.assertTrue(LightFuel.remaining(level, pos) == 0, "Unlit pedestals start without fuel");
                try {
                    var nativeIgnition = blocks.get(i).getClass().getMethod("setFire", net.minecraft.world.level.Level.class,
                        BlockPos.class, net.minecraft.world.level.block.state.BlockState.class, boolean.class);
                    helper.assertFalse((boolean) nativeIgnition.invoke(blocks.get(i), level, pos, level.getBlockState(pos), false),
                        "Additional Lights cannot start an empty pedestal through its placement or redstone ignition");
                } catch (ReflectiveOperationException exception) {
                    throw new IllegalStateException("Could not exercise Additional Lights native ignition", exception);
                }
                var rejected = interact(helper, pos, new ItemStack(Items.STICK));
                helper.assertTrue(rejected.getUseBlock().isFalse() && level.isEmptyBlock(pos.above()), "Non-fuel items cannot start an Additional Lights flame");
                var event = interact(helper, pos, new ItemStack(fuels.get(i)));
                helper.assertTrue(event.isCanceled() && event.getEntity().getMainHandItem().isEmpty(), "Lighting a pedestal consumes one fuel item");
                helper.assertTrue(level.getBlockState(pos.above()).getLightEmission(level, pos.above()) > 0, "Fuel creates a native flame above the pedestal");
            }
            helper.assertTrue(LightFuel.remaining(level, pos) == expected, "Additional Lights gets the assigned duration");
            var state = level.getBlockState(pos);
            if (i == 0) {
                helper.assertFalse(WeatherLighting.weatherAffected(state), "Fire pits have no storm extinguishing check");
            } else if (i == 1) {
                assertLanternWeather(helper, state);
                helper.assertTrue(level.getBlockTicks().hasScheduledTick(pos, blocks.get(i)), "A standing torch schedules its weather check");
            } else {
                var torch = Blocks.TORCH.defaultBlockState();
                helper.assertTrue(WeatherLighting.chance(state, true, true) == WeatherLighting.chance(torch, true, true)
                    && WeatherLighting.chance(state, true, false) == WeatherLighting.chance(torch, true, false),
                    "AlTorches have the same rain and storm chances as normal torches");
                helper.assertTrue(WeatherLighting.chance(state, false, true) == 0, "Sheltered AlTorches stay lit in storms");
                helper.assertTrue(level.getBlockTicks().hasScheduledTick(pos, blocks.get(i)), "A placed AlTorch schedules its weather check");
            }
            LightFuel.setRemaining(level, pos, 20);
            positions.add(pos);
        }
        helper.runAfterDelay(25, () -> {
            for (int i = 0; i < positions.size(); i++) {
                var pos = positions.get(i);
                var state = level.getBlockState(pos);
                helper.assertTrue(state.is(blocks.get(i)), "Burnout keeps the Additional Lights fixture");
                var flamePos = i < 2 ? pos.above() : pos;
                helper.assertTrue(level.getBlockState(flamePos).getLightEmission(level, flamePos) == 0, "Burnout extinguishes the Additional Lights flame");
                var event = interact(helper, pos, new ItemStack(fuels.get(i)));
                helper.assertTrue(event.isCanceled() && level.getBlockState(flamePos).getLightEmission(level, flamePos) > 0, "Matching fuel relights after burnout: " + state + ", accepted=" + event.isCanceled()
                    + ", current=" + level.getBlockState(pos) + ", flame=" + level.getBlockState(flamePos));
                if (i >= 2) helper.assertTrue(event.getEntity().getMainHandItem().getDamageValue() == 1, "Relighting an AlTorch costs one durability");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void burnout_config_pauses_fuel_and_allows_empty_lanterns_to_be_toggled(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        support(helper, pos);
        var lantern = Blocks.LANTERN.defaultBlockState();
        level.setBlockAndUpdate(pos, lantern);
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getGameTime() % 20 == 0, "Wait for the fuel tick");
            boolean original = LightFuel.BURNOUT_ENABLED.get();
            LightFuel.BURNOUT_ENABLED.set(false);
            try {
                LightFuel.setRemaining(level, pos, 20);
                LightFuel.tick(new LevelTickEvent.Post(() -> true, level));
                helper.assertTrue(LightFuel.remaining(level, pos) == 20 && level.getBlockState(pos).getLightEmission() > 0,
                    "Disabled burnout pauses a placed light's countdown");

                var emptyLantern = new ItemStack(Items.LANTERN);
                LightItemFuel.setStage(emptyLantern, 0, false);
                LightItemFuel.toggle(emptyLantern);
                helper.assertTrue(LightItemFuel.lit(emptyLantern), "An empty lantern can switch on without fuel");
            } finally {
                LightFuel.BURNOUT_ENABLED.set(original);
            }
        });
    }

    private static void assertLanternWeather(GameTestHelper helper, net.minecraft.world.level.block.state.BlockState state) {
        var lantern = Blocks.LANTERN.defaultBlockState();
        helper.assertTrue(WeatherLighting.chance(state, true, true) == WeatherLighting.chance(lantern, true, true),
            "Exposed lights use the lantern thunderstorm chance");
        helper.assertTrue(WeatherLighting.chance(state, true, false) == 0 && WeatherLighting.chance(state, false, true) == 0,
            "Ordinary rain and sheltered thunderstorms do not extinguish lantern-style lights");
    }

    private static Block block(GameTestHelper helper, String id) {
        var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(null);
        helper.assertTrue(block != null, "Missing expected block " + id);
        return block;
    }

    private static void support(GameTestHelper helper, BlockPos pos) {
        for (var side : Direction.values()) {
            if (side != Direction.UP) helper.getLevel().setBlockAndUpdate(pos.relative(side), Blocks.STONE.defaultBlockState());
        }
    }

    private static PlayerInteractEvent.RightClickBlock interact(GameTestHelper helper, BlockPos pos, ItemStack fuel) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, fuel);
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        LightInteractions.interact(event);
        return event;
    }
}
