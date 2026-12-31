package dev.veilreach;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veilreach.mixin.KeyMappingAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class VeilReach {
    public static final KeyMapping TOGGLE = Keys.TOGGLE;
    public static final KeyMapping CONFIGURE = Keys.SETTINGS;
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("VeilReach");
    private static java.lang.ref.WeakReference<LocalPlayer> notified = new java.lang.ref.WeakReference<>(null);
    private static boolean checkedOutline;
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("veilreach.properties");
    private static Settings prefs = Settings.load(CONFIG);
    private static Allowlist.Filter filter;
    static Allowlist.Filter allowed() {
        if (filter == null) filter = new Allowlist.Filter(prefs.values());
        return filter;
    }
    static Settings settings() { return prefs; }
    static void apply(Settings value) {
        prefs=value;
        filter=null;
        reset();
    }
    static boolean commitDraft(Settings value) {
        if (!value.save(CONFIG)) return false;
        apply(value);
        return true;
    }
    static boolean save(Settings value) {
        apply(value);
        return prefs.save(CONFIG);
    }
    private static final Focus focus = new Focus(), attackFocus = new Focus();
    private static int ready;
    private static float cueProgress = Cue.HIDDEN;
    static int readyButtons() { return ready; }
    public static void drawCue(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        Cue.draw(g, prefs, readyButtons(), cueProgress, g.guiWidth()/2, g.guiHeight()/2+15);
    }

    private static Outline outline(Minecraft mc, Aim aim, double dist, int vision) {
        float progress = aim == null ? 0 : progress(mc, aim);
        return Outline.style(prefs,dist,vision,progress);
    }
    private static void clearFocus() {
        ready = 0;
        cueProgress = Cue.HIDDEN;
        focus.clear();
        attackFocus.clear();
    }
    private static final List<BlockPos> nearby = new ArrayList<>();
    private static int scannedTick = Integer.MIN_VALUE;
    private static boolean consumedPress, consumedAttack;
    private static Mining mining;
    private static java.lang.ref.WeakReference<ClientLevel> lastWorld = new java.lang.ref.WeakReference<>(null);

    private VeilReach() {}

    private static void reset() {
        clearFocus();
        nearby.clear();
        scannedTick = Integer.MIN_VALUE;
        consumedPress = false;
    }

    // A loader-only install can lack the resource loader that reads mod language files.
    private static Component notice(Minecraft mc, String key, Object... args) {
        boolean zh = mc.options.languageCode != null && mc.options.languageCode.startsWith("zh_");
        String fallback = switch (key) {
            case "veilreach.join_on" -> zh ? "隔墙交互已开启 · 按 %s 切换" : "VeilReach on · Press %s to toggle";
            case "veilreach.join_off" -> zh ? "隔墙交互已关闭 · 按 %s 开启" : "VeilReach off · Press %s to enable";
            case "veilreach.on" -> zh ? "隔墙交互已开启 · 轮廓变色后按对应操作键" : "VeilReach on · Wait for the outline to change color";
            case "veilreach.off" -> zh ? "隔墙交互已关闭" : "VeilReach off";
            default -> zh ? "隔墙交互已切换，但无法保存配置" : "VeilReach toggled, but could not save preferences";
        };
        return Component.translatableWithFallback(key, fallback, args);
    }

    static void toggle(Minecraft mc) {
        prefs = prefs.toggle();
        reset();
        boolean saved = prefs.save(CONFIG);
        String message = saved ? (prefs.enabled() ? "veilreach.on" : "veilreach.off") : "veilreach.save_failed";
        mc.player.sendOverlayMessage(notice(mc, message));
        LOG.info("[VeilReach] Toggle: enabled={}, key={}, saved={}", prefs.enabled(), TOGGLE.saveString(), saved);
        notified = new java.lang.ref.WeakReference<>(mc.player);
    }

    public static void input(Minecraft mc) {
        checkMining(mc);
        if (mc.player == null) { reset(); return; }
        if (!mc.options.keyAttack.isDown()) consumedAttack = false;
        if (!mc.options.keyUse.isDown()) consumedPress = false;
        while (TOGGLE.consumeClick()) if (!Keys.registered) toggle(mc);
        while (CONFIGURE.consumeClick()) { /* MaLiLib dispatches the action. */ }
        if (mc.player.tickCount >= 30 && notified.get() != mc.player && mc.level != null && mc.isWindowActive()) {
            notified = new java.lang.ref.WeakReference<>(mc.player);
            mc.player.sendOverlayMessage(notice(mc, prefs.enabled() ? "veilreach.join_on" : "veilreach.join_off",
                    TOGGLE.getTranslatedKeyMessage()));
            LOG.info("[VeilReach] Ready: enabled={}, key={}, dwell={}ms, range={}", prefs.enabled(), TOGGLE.saveString(),
                    prefs.dwellMs(), mc.player.blockInteractionRange());
        }
        if (!active(mc)) clearFocus();
    }

    private static boolean canRenderOverlay(Minecraft mc) {
        return prefs.enabled() && prefs.values().visionDistance > 0 && mc.player != null && mc.level != null && mc.gameMode != null
            && mc.getCameraEntity() == mc.player && mc.player.isAlive() && !mc.player.isSpectator()
            && !mc.isPaused() && mc.isWindowActive() && mc.gui.overlay() == null;
    }

    private static boolean active(Minecraft mc) {
        return canRenderOverlay(mc) && mc.gui.screen() == null;
    }

    public interface TextureSink {
        void extract(Minecraft mc, BlockPos pos, BlockState state, float partial, int alpha);
        default void extractEntity(Minecraft mc, Entity entity, float partial, int alpha) {}
    }

    private record Weapon(int id, Object item, Object range) {}
    private record Tool(Object block, Object item) {}
    private record Aim(Object key, Object kind, HitResult result, boolean use, Object attack) {}
    private record Scene(List<Targets.Candidate> visible, List<Targets.Candidate> pickable) {}

    private static Scene entities(Minecraft mc, Vec3 eye, float part, double reach) {
        double span = (reach + 1.0) * 2;
        List<Targets.Candidate> visible = new ArrayList<>();
        List<Targets.Candidate> pickable = new ArrayList<>();
        for (Entity entity : mc.level.getEntities(mc.player, AABB.ofSize(eye, span, span, span),
                e -> e != mc.player && !e.isRemoved() && !e.isSpectator())) {
            if (!mc.level.getWorldBorder().isWithinBounds(entity.blockPosition())) continue;
            boolean allowed = allowed().accepts(entity.getType());
            boolean canPick = entity.isPickable() && !entity.isPassengerOfSameVehicle(mc.player);
            if (!allowed && !canPick) continue;
            AABB box = entity.getInterpolatedBoundingBox(part);
            if (box.hasNaN()) continue;
            AABB pickBox = canPick ? box.inflate(entity.getPickRadius()) : null;
            if (box.getXsize() <= 0 || box.getYsize() <= 0 || box.getZsize() <= 0) box = box.inflate(0.0625);
            var candidate = new Targets.Candidate(entity, box, pickBox, allowed);
            if (allowed) visible.add(candidate);
            if (canPick) pickable.add(candidate);
        }
        return new Scene(visible, pickable);
    }

    private static Targets.Hit look(Minecraft mc, Targets.Sight sight, float part) {
        if (mc.hitResult instanceof BlockHitResult hit && hit.isWorldBorderHit()) {
            return new Targets.Hit(null, false);
        }
        Vec3 end = sight.eye().add(mc.player.getViewVector(part).scale(prefs.values().visionDistance));
        return sight.trace(end, null);
    }

    private static Aim aimed(Minecraft mc, Targets.Hit target, Vec3 eye, double reach, double entityReach) {
        if (!target.occluded()) return null;
        if (target.result() instanceof EntityHitResult hit) {
            Entity e = hit.getEntity();
            if (!e.isAlive()) return null;
            boolean use = eye.distanceToSqr(hit.getLocation()) <= entityReach * entityReach
                    && mc.player.isWithinEntityInteractionRange(e, 0);
            ItemStack held = mc.player.getMainHandItem();
            var range = mc.player.getAttackRangeWith(held);
            // Piercing weapons run their own server-side trace and ignore the picked entity.
            Weapon attack = !held.has(net.minecraft.core.component.DataComponents.PIERCING_WEAPON)
                && e.isAttackable() && range.isInRange(mc.player, hit.getLocation())
                && mc.player.isWithinAttackRange(held, e.getInterpolatedBoundingBox(1), 0)
                ? new Weapon(e.getId(), held.getItem(), range) : null;
            return use || attack != null ? new Aim(e.getUUID(), e.getId(), hit, use, attack) : null;
        }
        if (!(target.result() instanceof BlockHitResult block)) return null;
        BlockPos pos = block.getBlockPos();
        if (!mc.level.getWorldBorder().isWithinBounds(pos)
            || eye.distanceToSqr(block.getLocation()) > reach * reach
            || !mc.player.isWithinBlockInteractionRange(pos, 0.0)) return null;
        var type = mc.level.getBlockState(pos).getBlock();
        var held = mc.player.getMainHandItem();
        Tool tool = Mining.permitted(mc, pos) && !mc.player.cannotAttackWithItem(held, 0)
            ? new Tool(type, held.getItem()) : null;
        return new Aim(pos, type, block, true, tool);
    }

    private static void scan(ClientLevel world, LocalPlayer player, Vec3 eye, double reach) {
        if (scannedTick == player.tickCount) return;
        scannedTick = player.tickCount;
        nearby.clear();
        // Small margin for interpolation. Every candidate is range checked again at draw time.
        double r = reach + 0.75;
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(eye.x - r), Mth.floor(eye.y - r), Mth.floor(eye.z - r),
                Mth.floor(eye.x + r), Mth.floor(eye.y + r), Mth.floor(eye.z + r))) {
            // Reject corners of the scan cube before looking up any block state.
            if (p.distToCenterSqr(eye) > (r+1.5)*(r+1.5)) continue;
            if (!world.isOutsideBuildHeight(p) && allowed().accepts(world.getBlockState(p))) {
                nearby.add(p.immutable());
            }
        }
    }

    public static void render(Minecraft mc, TextureSink textures) {
        if (!canRenderOverlay(mc)) { reset(); return; }
        var screen = mc.gui.screen();
        if (screen != null) {
            if (!(screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen
                    || screen instanceof ContainerScreen)) {
                reset();
                return;
            }
            clearFocus();
            consumedPress = false;
        }
        ClientLevel world = mc.level;
        LocalPlayer player = mc.player;
        if (lastWorld.get() != world) {
            reset();
            checkedOutline = false;
            lastWorld = new java.lang.ref.WeakReference<>(world);
        }
        double reach = player.blockInteractionRange();
        double entityReach = player.entityInteractionRange();
        if (!Double.isFinite(reach) || !Double.isFinite(entityReach) || Math.max(reach, entityReach) <= 0) { reset(); return; }
        float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = player.getEyePosition(part);
        CollisionContext ctx = CollisionContext.of(player);
        int vision = prefs.values().visionDistance;
        scan(world, player, eye, vision);
        Scene scene = entities(mc, eye, part, vision);
        var sight = new Targets.Sight(world, ctx, eye, scene.pickable());
        Targets.Hit target = look(mc, sight, part);
        Aim aim = screen == null ? aimed(mc, target, eye, reach, entityReach) : null;
        if (aim != null && aim.key() instanceof BlockPos p && !nearby.contains(p)) nearby.add(p);
        boolean drawn = false;
        BlockPos direct = mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK
            ? h.getBlockPos() : null;
        var frustum=mc.gameRenderer==null?null:mc.gameRenderer.mainCamera().getCullFrustum();
        for (BlockPos pos : nearby) {
            boolean onOccludedRay = target.hiddenAt(pos);
            if (!onOccludedRay && pos.equals(direct)) continue;
            boolean targeted = aim != null && pos.equals(aim.key());
            if (!targeted && frustum!=null && !frustum.isVisible(new AABB(pos).inflate(.6))) continue;
            if (!world.getWorldBorder().isWithinBounds(pos)) continue;
            BlockState state = world.getBlockState(pos);
            if (!allowed().accepts(state)) continue;
            VoxelShape shape = state.getShape(world, pos, ctx);
            if (shape.isEmpty()) continue;
            double dist = Math.sqrt(shape.bounds().move(pos).distanceToSqr(eye));
            if (onOccludedRay || (dist <= vision && sight.hidden(pos, shape, vision))) {
                outline(mc, targeted ? aim : null, dist, vision).draw(pos, shape);
                drawn |= targeted;
                int alpha = Outline.textureAlpha(prefs, dist, vision);
                if (alpha > 0) textures.extract(mc, pos, state, part, alpha);
            }
        }
        Vec3 camera = mc.gameRenderer == null ? eye : mc.gameRenderer.mainCamera().position();
        for (Targets.Candidate candidate : scene.visible()) {
            Entity entity = candidate.entity();
            boolean onOccludedRay = target.occluded() && target.result() instanceof EntityHitResult hit
                && hit.getEntity() == entity;
            if (!onOccludedRay && mc.hitResult instanceof EntityHitResult directHit && directHit.getEntity() == entity) continue;
            AABB box = candidate.box();
            double dist = Math.sqrt(box.distanceToSqr(eye));
            if (dist > vision) continue;
            boolean targeted = aim != null && aim.result() instanceof EntityHitResult h && h.getEntity() == entity;
            if (!onOccludedRay) {
                Vec3 center = box.getCenter();
                Vec3 front = box.clip(eye, center).orElse(null);
                if (front == null) continue;
                Targets.Hit probe = sight.trace(front, entity);
                if (probe.result() != null || !probe.occluded()) continue;
            }
            // The cart and some mobs extend outside their selection box. Keep the projected
            // edges in place but draw them in front of the model in the overlay depth buffer.
            AABB lines = new AABB(camera.lerp(box.getMinPosition(), 0.5), camera.lerp(box.getMaxPosition(), 0.5));
            outline(mc, targeted ? aim : null, dist, vision).draw(BlockPos.ZERO, Shapes.create(lines));
            drawn |= targeted;
            int alpha = Outline.textureAlpha(prefs, dist, vision);
            if (alpha > 0) textures.extractEntity(mc, entity, part, alpha);
        }
        if (screen == null && !drawn) clearFocus();
        if (drawn && !checkedOutline) {
            checkedOutline = true;
            LOG.info("[VeilReach] First behind-wall target acquired, outline submitted");
        }
    }

    private static float progress(Minecraft mc, Aim aim) {
        cueProgress = Cue.HIDDEN;
        if (mining != null) {
            // Keep the active block visible, but don't arm another click during a break.
            if (mining.pos().equals(aim.key()) && mining.valid(mc) && aim.attack() != null) {
                if (prefs.values().independentLocks) focus.keepArmed(aim.key(), aim.kind(), Util.getMillis());
                ready = Cue.ATTACK;
                return 1;
            }
            clearFocus();
            return 0;
        }
        if (mc.player.isHandsBusy() || mc.player.isUsingItem() || mc.gameMode.isDestroying()) {
            clearFocus();
            return 0;
        }
        long now = Util.getMillis();
        float use = step(focus, mc.options.keyUse, aim.key(), aim.use() ? aim.kind() : null, now);
        float attack = step(attackFocus, mc.options.keyAttack, aim.key(), aim.attack(), now);
        ready = (attack == 1 ? Cue.ATTACK : 0) | (use == 1 ? Cue.USE : 0);
        float progress = Math.max(attack, use);
        if (ready == 0) cueProgress = progress;
        return Math.max(0, progress);
    }

    private static float step(Focus timer, KeyMapping key, Object target, Object kind, long now) {
        if (kind != null) {
            if (((KeyMappingAccessor)key).veilreach$queuedClicks() > 0)
                return timer.pending(target, kind, now) == 1 ? 1 : Cue.HIDDEN;
            if (!key.isDown()) return timer.frame(target, kind, now, prefs.dwellMs());
        }
        timer.clear();
        return Cue.HIDDEN;
    }

    private static void consumed(int bit) {
        if (!prefs.values().independentLocks) clearFocus();
        else ready &= ~bit;
    }

    private static Aim claim(Minecraft mc, boolean attack) {
        cueProgress = Cue.HIDDEN;
        LocalPlayer player = mc.player;
        if (player.isHandsBusy() || player.isUsingItem() || mc.gameMode.isDestroying()) {
            clearFocus();
            return null;
        }
        Aim hit = currentAim(mc);
        if (hit == null) { clearFocus(); return null; }
        long now = Util.getMillis();
        // A changed target invalidates both timers, even if only one key was pressed.
        Object useKind = hit.use() ? hit.kind() : null;
        if (!focus.retain(hit.key(), useKind, now)) ready &= ~Cue.USE;
        if (!attackFocus.retain(hit.key(), hit.attack(), now)) ready &= ~Cue.ATTACK;
        Object kind = attack ? hit.attack() : useKind;
        if (kind == null || !(attack ? attackFocus : focus).consume(hit.key(),kind,now)) return null;
        consumed(attack ? Cue.ATTACK : Cue.USE);
        return hit;
    }

    // Always recast at the current tick. Never trust the last rendered hit on its own.
    private static Aim currentAim(Minecraft mc) {
        var player = mc.player;
        Vec3 eye = player.getEyePosition();
        double reach = player.blockInteractionRange(), er = player.entityInteractionRange();
        if (!Double.isFinite(reach) || !Double.isFinite(er)) return null;
        var scene = entities(mc, eye, 1, prefs.values().visionDistance);
        var sight = new Targets.Sight(mc.level, CollisionContext.of(player), eye, scene.pickable());
        return aimed(mc, look(mc, sight, 1), eye, reach, er);
    }

    public static HitResult attack(Minecraft mc) {
        if (consumedAttack || !active(mc) || lastWorld.get() != mc.level) return null;
        Aim target = claim(mc,true);
        if (target == null) return null;
        consumedAttack = true;
        if (target.result() instanceof BlockHitResult block) mining = new Mining(mc, block.getBlockPos());
        return target.result();
    }

    public static boolean holdingAttack() { return consumedAttack; }

    public static void stopMining(Minecraft mc) {
        var previous = mining;
        if (previous == null) return;
        mining = null;
        boolean release = prefs.values().independentLocks && active(mc) && !mc.options.keyAttack.isDown()
            && previous.valid(mc);
        Aim hit = release ? currentAim(mc) : null;
        if (hit != null && previous.pos().equals(hit.key()) && hit.use()
                && focus.keepArmed(hit.key(), hit.kind(), Util.getMillis())) {
            ready = Cue.USE;
        } else clearFocus();
        if (previous.owns(mc)) previous.mode().stopDestroyBlock();
        // Keep consumedAttack set until release, even if the block vanished.
    }

    // Tick also runs when a screen or overlay suppresses handleKeybinds.
    public static void checkMining(Minecraft mc) {
        if (mining != null && (!active(mc) || !mc.options.keyAttack.isDown() || !mining.valid(mc)))
            stopMining(mc);
    }

    public static boolean mining(Minecraft mc) {
        if (mining == null) return false;
        if (mining.valid(mc)) return true;
        stopMining(mc);
        return false;
    }

    public static BlockHitResult continueMining(Minecraft mc) {
        checkMining(mc);
        if (mining == null) return null;
        Aim hit = currentAim(mc);
        if (hit != null && hit.attack() != null && hit.result() instanceof BlockHitResult block
            && mining.pos().equals(block.getBlockPos())) return block;
        stopMining(mc);
        return null;
    }

    /** Return true only if vanilla should skip this particular use invocation. */
    public static boolean use(Minecraft mc, boolean freshPress) {
        if (!active(mc) || lastWorld.get() != mc.level) { reset(); return false; }
        if (!freshPress) return consumedPress;
        consumedPress = false;
        Aim hit = claim(mc,false);
        if (hit == null) return false;
        LocalPlayer player = mc.player;
        consumedPress = true;
        InteractionHand hand = InteractionHand.MAIN_HAND;
        ItemStack held = player.getItemInHand(hand);
        if (!held.isItemEnabled(mc.level.enabledFeatures())) return true;
        int count = held.getCount();
        var animation = held.getInteractAnimation();
        if (hit.result() instanceof EntityHitResult entityHit) {
            InteractionResult outcome = mc.gameMode.interact(player, entityHit.getEntity(), entityHit, hand);
            if (outcome instanceof InteractionResult.Success success &&
                success.swingSource() == InteractionResult.SwingSource.PREDICTED) player.swing(hand, animation, false);
            return true;
        }
        InteractionResult result = mc.gameMode.useItemOn(player, hand, (BlockHitResult) hit.result());
        if (result instanceof InteractionResult.Success success &&
                success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
            player.swing(hand, animation, false);
            if (!held.isEmpty() && (held.getCount() != count || player.hasInfiniteMaterials())) player.itemUsed(hand);
        }
        return true;
    }
}
