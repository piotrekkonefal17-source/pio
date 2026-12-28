package com.hollow;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

// The empty flat world: a freeze has a 25% chance to take you there.
public class Meadow {
    public static final ResourceKey<Level> KEY =
        ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(HollowMod.ID, "meadow"));
    private static final int FLOOR = -60;               // first air block above the flat grass

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        CompoundTag data = player.getPersistentData();
        boolean inside = player.level().dimension() == KEY;

        boolean frozen = player.hasEffect(HollowMod.FREEZE);
        if (frozen && !data.getBoolean("hollowWasFrozen") && !inside && player.getRandom().nextInt(100) < 25) {
            data.putBoolean("hollowTaken", true);
        }
        data.putBoolean("hollowWasFrozen", frozen);
        if (data.getBoolean("hollowTaken") && !frozen) {
            data.remove("hollowTaken");
            take(player);
            return;
        }

        // caught: freeze, then black, and home again
        int caught = data.getInt("hollowCaught");
        if (caught > 0) {
            data.putInt("hollowCaught", --caught);
            if (caught == 40) player.addEffect(new MobEffectInstance(HollowMod.BLACKOUT, 80, 0, false, false, false));
            if (caught == 0) sendHome(player);
            return;
        }

        if (!inside) {
            data.remove("hollowTime");
            return;
        }
        int time = data.getInt("hollowTime") + 1;
        data.putInt("hollowTime", time);
        if (time >= 240 && time % 100 == 40
                && player.serverLevel().getEntitiesOfClass(StrangerEntity.class, player.getBoundingBox().inflate(128)).isEmpty()) {
            StrangerEntity.appear(player);
        }
    }

    static void caught(ServerPlayer player) {
        player.getPersistentData().putInt("hollowCaught", 100);
        player.addEffect(new MobEffectInstance(HollowMod.FREEZE, 60, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, 4, false, false, false));
    }

    static void take(ServerPlayer player) {
        ServerLevel meadow = player.server.getLevel(KEY);
        if (meadow == null) return;
        CompoundTag data = player.getPersistentData();
        data.putString("hollowFrom", player.level().dimension().location().toString());
        data.putDouble("hollowX", player.getX());
        data.putDouble("hollowY", player.getY());
        data.putDouble("hollowZ", player.getZ());
        data.putInt("hollowTime", 0);
        meadow.getChunk(0, 0);
        if (!meadow.getBlockState(new BlockPos(0, FLOOR - 1, 0)).is(Blocks.COBBLESTONE)) buildHouse(meadow);
        player.stopRiding();
        player.teleportTo(meadow, 0.5, FLOOR, 12.5, 180, 0);
    }

    private static void sendHome(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        var from = ResourceLocation.tryParse(data.getString("hollowFrom"));
        ServerLevel home = from == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, from));
        player.removeEffect(HollowMod.FREEZE);
        data.putBoolean("hollowWasFrozen", false);
        if (home == null || !data.contains("hollowX")) home = player.server.overworld();
        double x = data.contains("hollowX") ? data.getDouble("hollowX") : home.getSharedSpawnPos().getX();
        double y = data.contains("hollowY") ? data.getDouble("hollowY") : home.getSharedSpawnPos().getY();
        double z = data.contains("hollowZ") ? data.getDouble("hollowZ") : home.getSharedSpawnPos().getZ();
        player.teleportTo(home, x, y, z, player.getYRot(), 0);
        for (var stranger : player.server.getLevel(KEY).getEntitiesOfClass(StrangerEntity.class,
                new net.minecraft.world.phys.AABB(-3000, -70, -3000, 3000, 40, 3000))) stranger.discard();
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, FLOOR + y, z), state, 2);
    }

    private static void buildHouse(ServerLevel level) {
        for (int x = -5; x <= 5; x++) {
            for (int z = -4; z <= 4; z++) {
                set(level, x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                boolean edge = Math.abs(x) == 5 || Math.abs(z) == 4, corner = Math.abs(x) == 5 && Math.abs(z) == 4;
                for (int y = 0; y < 4; y++) {
                    if (!edge) continue;
                    boolean window = !corner && y >= 1 && y <= 2 && (z == 0 || Math.abs(x) == 3);
                    set(level, x, y, z, corner ? Blocks.OAK_LOG.defaultBlockState()
                        : window ? Blocks.GLASS.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
        }
        for (int step = 0; step <= 4; step++) {          // stepped roof
            for (int x = -6 + step; x <= 6 - step; x++) {
                for (int z = -5 + step; z <= 5 - step; z++) {
                    if (step == 4 || x == -6 + step || x == 6 - step || z == -5 + step || z == 5 - step) {
                        set(level, x, 4 + step, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
            }
        }
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        set(level, 0, 0, 4, door);
        set(level, 0, 1, 4, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        set(level, -4, 0, -3, Blocks.CRAFTING_TABLE.defaultBlockState());
        set(level, -3, 0, -3, Blocks.FURNACE.defaultBlockState());
        set(level, -4, 2, 3, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, false));
        set(level, -4, 1, 3, Blocks.BOOKSHELF.defaultBlockState());
        set(level, -4, 0, 3, Blocks.BOOKSHELF.defaultBlockState());
        set(level, 4, 0, 3, Blocks.TORCH.defaultBlockState());
        set(level, 4, 0, -3, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(new BlockPos(4, FLOOR, -3)) instanceof ChestBlockEntity chest) {
            ItemStack[] loot = {worn(Items.IRON_SWORD), worn(Items.IRON_PICKAXE), worn(Items.IRON_HELMET),
                worn(Items.IRON_CHESTPLATE), worn(Items.IRON_LEGGINGS), worn(Items.IRON_BOOTS),
                new ItemStack(Items.BREAD, 4), new ItemStack(Items.APPLE, 3), new ItemStack(Items.COOKED_BEEF, 2)};
            for (int i = 0; i < loot.length; i++) chest.setItem(i * 3 % 27 + i / 9, loot[i]);
        }
        set(level, 2, 0, 7, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
        if (level.getBlockEntity(new BlockPos(2, FLOOR, 7)) instanceof SignBlockEntity sign) {
            sign.updateText(text -> text.setMessage(1, Component.literal("Hello? is"))
                .setMessage(2, Component.literal("anybody here?")), true);
        }
    }

    private static ItemStack worn(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(stack.getMaxDamage() - 12);       // almost broken
        return stack;
    }

    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hollowmeadow")
            .requires(source -> source.hasPermission(2))
            .executes(context -> { take(context.getSource().getPlayerOrException()); return 1; })
            .then(Commands.literal("stranger")
                .executes(context -> { StrangerEntity.appear(context.getSource().getPlayerOrException()); return 1; }))
            .then(Commands.literal("home")
                .executes(context -> { sendHome(context.getSource().getPlayerOrException()); return 1; })));
    }
}
