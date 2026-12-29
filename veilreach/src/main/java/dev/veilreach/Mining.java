package dev.veilreach;

import dev.veilreach.mixin.MiningAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GameMasterBlock;

/** One physical press owns at most one vanilla break, including instant breaks. */
record Mining(ClientLevel level, LocalPlayer player, MultiPlayerGameMode mode, GameType gameType,
              BlockPos pos, Block block, ItemStack tool) {
    Mining(Minecraft mc, BlockPos pos) {
        this(mc.level, mc.player, mc.gameMode, mc.gameMode.getPlayerMode(), pos.immutable(),
             mc.level.getBlockState(pos).getBlock(), mc.player.getMainHandItem().copy());
    }

    static boolean permitted(Minecraft mc, BlockPos pos) {
        var player = mc.player;
        var held = player.getMainHandItem();
        var state = mc.level.getBlockState(pos);
        return !held.has(DataComponents.PIERCING_WEAPON) && held.isItemEnabled(mc.level.enabledFeatures())
            && !player.blockActionRestricted(mc.level, pos, mc.gameMode.getPlayerMode())
            && (!(state.getBlock() instanceof GameMasterBlock) || player.canUseGameMasterBlocks())
            && (player.isCreative() || state.getDestroySpeed(mc.level, pos) >= 0)
            && held.canDestroyBlock(state, mc.level, pos, player);
    }

    boolean owns(Minecraft mc) {
        return mc.level == level && mc.player == player && mc.gameMode == mode
            && mode.isDestroying() && pos.equals(((MiningAccessor)mode).veilreach$destroyPos());
    }

    boolean valid(Minecraft mc) {
        return owns(mc) && mode.getPlayerMode() == gameType && level.getBlockState(pos).is(block)
            && !player.isHandsBusy() && !player.isUsingItem()
            && ItemStack.isSameItemSameComponents(tool, player.getMainHandItem());
    }
}
