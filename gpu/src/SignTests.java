package dev.veilreach;

import com.mojang.authlib.GameProfile;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.phys.EntityHitResult;

public final class SignTests {
    private static final BlockPos SIGN = new BlockPos(8, 101, 3);
    private static final String TEXT = "VeilReach";
    private static final int DWELL = 350;
    private enum Phase { SETUP, SPAWN, CHECKED, UNCHECKED, EDIT, SAVE }

    private Phase phase = Phase.SETUP;
    private Settings previous;
    private RemotePlayer blocker;
    private long seenAt = -1;
    private CompletableFuture<Boolean> saved;

    public boolean step(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        switch (phase) {
            case SETUP -> {
                previous = VeilReach.settings();
                var settings = previous.edit();
                settings.blocks = Set.of("minecraft:oak_wall_sign");
                settings.entities = Set.of("minecraft:player");
                settings.dwellMs = DWELL;
                VeilReach.apply(new Settings(settings));
                server.execute(() -> {
                    var player = server.getPlayerList().getPlayers().getFirst();
                    var level = player.level();
                    for (int z = 0; z <= 4; z++) {
                        level.setBlockAndUpdate(new BlockPos(8, 99, z), Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                    level.setBlockAndUpdate(SIGN.south(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(SIGN, Blocks.OAK_WALL_SIGN.defaultBlockState()
                        .setValue(WallSignBlock.FACING, Direction.NORTH));
                    player.teleportTo(level, 8.5, 100, 0.5, Set.of(), 0f, 0f, false);
                });
                phase = Phase.SPAWN;
            }
            case SPAWN -> {
                if (mc.player.distanceToSqr(8.5, 100, 0.5) > 0.1 || !mc.level.getBlockState(SIGN).is(Blocks.OAK_WALL_SIGN))
                    return false;
                blocker = new RemotePlayer(mc.level,
                    new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000124"), "SignBlocker"));
                blocker.setId(2147483002);
                blocker.snapTo(8.5, 100, 2.0, 180f, 0f);
                blocker.setNoGravity(true);
                mc.level.addEntity(blocker);
                phase = Phase.CHECKED;
            }
            case CHECKED -> {
                if (!hitsBlocker(mc)) return false;
                if (VeilReach.readyButtons() != 0) throw new AssertionError("Checked player must take priority over sign");
                long now = Util.getMillis();
                if (seenAt < 0) seenAt = now;
                if (now - seenAt < DWELL) return false;
                var settings = VeilReach.settings().edit();
                settings.entities = Set.of();
                VeilReach.apply(new Settings(settings));
                phase = Phase.UNCHECKED;
            }
            case UNCHECKED -> {
                if (!hitsBlocker(mc)) throw new AssertionError("Vanilla ray must still hit the unchecked player");
                if ((VeilReach.readyButtons() & Cue.USE) == 0) return false;
                capture(mc, "sign-locked");
                KeyMapping.click(mc.options.keyUse.getDefaultKey());
                phase = Phase.EDIT;
            }
            case EDIT -> {
                if (mc.gui.screen() == null) return false;
                if (!(mc.gui.screen() instanceof AbstractSignEditScreen editor))
                    throw new AssertionError("Expected sign editor but got " + mc.gui.screen());
                capture(mc, "sign-editor");
                for (char character : TEXT.toCharArray()) {
                    if (!editor.charTyped(new CharacterEvent(character))) throw new AssertionError("Sign did not accept input");
                }
                editor.onClose();
                phase = Phase.SAVE;
            }
            case SAVE -> {
                if (saved == null) {
                    saved = server.submit(() -> server.getPlayerList().getPlayers().getFirst().level()
                        .getBlockEntity(SIGN) instanceof SignBlockEntity sign
                        && TEXT.equals(sign.getText(SignTextSlot.FRONT).getMessages(false).getFirst().getString()));
                }
                if (!saved.isDone()) return false;
                if (!saved.join()) {
                    saved = null;
                    return false;
                }
                VeilReach.apply(previous);
                mc.level.removeEntity(blocker.getId(), Entity.RemovalReason.DISCARDED);
                System.out.println("PLAYER OCCLUSION SIGN EDIT PASS");
                return true;
            }
        }
        return false;
    }

    private boolean hitsBlocker(Minecraft mc) {
        return mc.hitResult instanceof EntityHitResult hit && hit.getEntity() == blocker;
    }

    private static void capture(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
            message -> System.out.println("SAVED " + name + " " + message.getString()));
    }
}
