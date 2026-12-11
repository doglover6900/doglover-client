// Frost Client (new file, not part of Spectre): PvP Bot (Combat).
// Aim Assist + Trigger Bot in one module that also walks for you: it locks onto the nearest enemy player, turns
// toward them smoothly, runs in, circles and zig-zags around them, jumps for critical hits, sprint-resets (W-tap)
// after each hit, swaps to an axe to break a raised shield and back to the sword, and only swings when the hit is
// fully charged and the crosshair is on the target. It presses the same movement keys you would (W/A/S/D, jump,
// sprint) and lets go of them when it stops. Aim Assist and Trigger Bot are separate modules and stay as they were.
package net.spectre.client.module.impl.combat;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.impl.combat.melee.MeleeAttacks;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

import java.util.Random;

public final class PvpBotModule extends ClientModule {
    private final ModeSetting priority;
    private final NumberSetting searchRange;
    private final NumberSetting keepDistance;
    private final NumberSetting aimSpeed;
    private final ModeSetting aimAt;
    private final ModeSetting movement;
    private final BooleanSetting jumpCrits;
    private final BooleanSetting wTap;
    private final BooleanSetting autoWeapon;
    private final BooleanSetting breakShields;
    private final BooleanSetting throughWalls;
    private final BooleanSetting ignoreFriends;
    private final BooleanSetting ignoreInvisible;
    private final BooleanSetting mobs;
    private final NumberSetting minCharge;

    private final Random random = new Random();
    private Entity target;
    private boolean pressing;
    private int strafeDir = 1, strafeTicks, tapTicks, jumpCooldown, lastAttackSerial = -1, stuckTicks;
    private float aimNoiseYaw, aimNoisePitch;
    private int swordSlot = -1;

    public PvpBotModule() {
        super("pvp-bot", "PvP Bot",
                "Locks onto the nearest enemy, moves around them and hits them for you: aim assist, trigger bot and movement in one.",
                ModuleCategory.COMBAT);
        priority = addSetting("target", new ModeSetting("Target", "Closest", "Closest", "Lowest Health", "Closest To Crosshair"));
        searchRange = addSetting("search-range", new NumberSetting("Search Range", 24.0F, 4.0F, 64.0F));
        searchRange.step(1.0F);
        keepDistance = addSetting("keep-distance", new NumberSetting("Keep Distance", 2.6F, 1.5F, 3.0F));
        keepDistance.step(0.1F);
        aimSpeed = addSetting("aim-speed", new NumberSetting("Aim Speed", 10.0F, 1.0F, 20.0F));
        aimSpeed.step(0.5F);
        aimAt = addSetting("aim-at", new ModeSetting("Aim At", "Chest", "Head", "Chest", "Legs"));
        movement = addSetting("movement", new ModeSetting("Movement", "Circle", "Circle", "Zig-Zag", "Straight"));
        jumpCrits = addSetting("jump-crits", new BooleanSetting("Jump Crits", true));
        wTap = addSetting("w-tap", new BooleanSetting("W-Tap", true));
        minCharge = addSetting("min-charge", new NumberSetting("Min Charge %", 95.0F, 50.0F, 100.0F));
        minCharge.step(1.0F);
        autoWeapon = addSetting("auto-weapon", new BooleanSetting("Auto Sword", true));
        breakShields = addSetting("break-shields", new BooleanSetting("Axe On Shields", true));
        throughWalls = addSetting("through-walls", new BooleanSetting("Through Walls", false));
        ignoreFriends = addSetting("ignore-friends", new BooleanSetting("Ignore Friends", true));
        ignoreInvisible = addSetting("ignore-invisible", new BooleanSetting("Ignore Invisible", false));
        mobs = addSetting("mobs", new BooleanSetting("Fight Mobs Too", false));
    }

    @Override
    protected void onEnable() {
        target = null;
        tapTicks = jumpCooldown = strafeTicks = stuckTicks = 0;
        lastAttackSerial = MeleeAttacks.attackSerial();
        on(TickEvent.TYPE, e -> tick());
        on(Render3DEvent.TYPE, e -> aim());
    }

    @Override
    protected void onDisable() {
        target = null;
        release();
    }

    // ---- target -------------------------------------------------------------------------------------------------

    private boolean valid(LocalPlayer me, Entity e, double range) {
        if (!(e instanceof LivingEntity le) || e == me || !le.isAlive() || le.isDeadOrDying() || e.isRemoved()) return false;
        if (!(e instanceof Player) && !(mobs.get() && e instanceof net.minecraft.world.entity.monster.Enemy)) return false;
        if (!MeleeAttacks.isHittable(me, e)) return false;
        if (ignoreFriends.get() && MeleeAttacks.isFriend(e)) return false;
        if (ignoreInvisible.get() && e.isInvisible()) return false;
        if (me.distanceTo(e) > range) return false;
        return throughWalls.get() || me.hasLineOfSight(e);
    }

    private Entity pick(Minecraft mc, LocalPlayer me) {
        double range = searchRange.get();
        Entity best = null;
        double bestScore = Double.MAX_VALUE;
        Iterable<? extends Entity> all = mobs.get() ? mc.level.entitiesForRendering() : mc.level.players();
        for (Entity e : all) {
            if (!valid(me, e, range)) continue;
            double score = switch (priority.get()) {
                case "Lowest Health" -> ((LivingEntity) e).getHealth() + ((LivingEntity) e).getAbsorptionAmount();
                case "Closest To Crosshair" -> Math.abs(Mth.wrapDegrees(yawTo(me, e) - me.getYRot()));
                default -> me.distanceToSqr(e);
            };
            if (score < bestScore) { bestScore = score; best = e; }
        }
        return best;
    }

    // ---- every tick: target, weapon, movement, attack -----------------------------------------------------------

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null || me.isSpectator()) {
            target = null;
            release();
            return;
        }
        if (target == null || !valid(me, target, searchRange.get() + 4.0)) target = pick(mc, me);
        if (target == null) {
            release();
            swapBackToSword(me);
            return;
        }
        weapon(me);
        move(mc, me);
        attack(mc, me);
    }

    private void weapon(LocalPlayer me) {
        if (!autoWeapon.get() && !breakShields.get()) return;
        boolean shield = breakShields.get() && target instanceof LivingEntity le && le.isBlocking() && MeleeAttacks.shieldBlocks(le, me);
        if (shield) {
            int axe = bestSlot(me, true);
            if (axe >= 0 && me.getInventory().getSelectedSlot() != axe) {
                if (swordSlot < 0) swordSlot = me.getInventory().getSelectedSlot();
                MeleeAttacks.select(me, axe);
            }
            return;
        }
        if (swordSlot >= 0) { swapBackToSword(me); return; }
        if (autoWeapon.get()) {
            int s = bestSlot(me, false);
            if (s >= 0 && s != me.getInventory().getSelectedSlot()) MeleeAttacks.select(me, s);
        }
    }

    private void swapBackToSword(LocalPlayer me) {
        if (swordSlot >= 0) {
            MeleeAttacks.select(me, swordSlot);
            swordSlot = -1;
        }
    }

    /** Best hotbar slot: the strongest axe (for shields) or the strongest sword/melee weapon. */
    private static int bestSlot(LocalPlayer me, boolean axe) {
        int best = -1;
        double bestDmg = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack s = me.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            boolean isAxe = s.is(ItemTags.AXES) || MeleeAttacks.disablesShields(s);
            if (axe ? !isAxe : (!MeleeAttacks.isMeleeWeapon(s) || isAxe && hasSword(me))) continue;
            double d = MeleeAttacks.attackDamage(s);
            if (d > bestDmg) { bestDmg = d; best = i; }
        }
        return best;
    }

    private static boolean hasSword(LocalPlayer me) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = me.getInventory().getItem(i);
            if (!s.isEmpty() && MeleeAttacks.isMeleeWeapon(s) && !(s.is(ItemTags.AXES)) && !MeleeAttacks.disablesShields(s)) return true;
        }
        return false;
    }

    private void move(Minecraft mc, LocalPlayer me) {
        Options o = mc.options;
        pressing = true;
        double dx = target.getX() - me.getX(), dz = target.getZ() - me.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double keep = keepDistance.get();

        boolean forward = dist > keep, back = dist < keep - 0.7;
        if (tapTicks > 0) { tapTicks--; forward = false; }   // sprint reset after a hit

        // strafing: circle keeps one side and flips now and then, zig-zag flips quickly, straight does none
        boolean close = dist < keep + 2.5;
        int left = 0;
        String mode = movement.get();
        if (!mode.equals("Straight") && close) {
            if (--strafeTicks <= 0 || me.horizontalCollision) {
                strafeDir = mode.equals("Zig-Zag") || me.horizontalCollision || random.nextInt(3) == 0 ? -strafeDir : strafeDir;
                strafeTicks = mode.equals("Zig-Zag") ? 6 + random.nextInt(6) : 18 + random.nextInt(25);
            }
            left = strafeDir;
        }

        // stuck against something while running in: jump over it
        stuckTicks = me.horizontalCollision && forward ? stuckTicks + 1 : 0;
        boolean jump = false;
        if (jumpCooldown > 0) jumpCooldown--;
        if (me.onGround() && jumpCooldown == 0) {
            boolean critJump = jumpCrits.get() && dist < keep + 1.2 && MeleeAttacks.charge(me) > 0.75F && !me.isInWater();
            if (critJump || stuckTicks > 2) { jump = true; jumpCooldown = 8; }
        }

        o.keyUp.setDown(forward);
        o.keyDown.setDown(back);
        o.keyLeft.setDown(left > 0);
        o.keyRight.setDown(left < 0);
        o.keyJump.setDown(jump);
        o.keySprint.setDown(forward && tapTicks == 0);
        if (forward && tapTicks == 0 && !me.isSprinting() && me.getFoodData().getFoodLevel() > 6) me.setSprinting(true);
    }

    private void attack(Minecraft mc, LocalPlayer me) {
        if (MeleeAttacks.attackSerial() != lastAttackSerial) {
            // something hit this tick (us or another module): count it for the W-tap
            lastAttackSerial = MeleeAttacks.attackSerial();
        }
        if (!MeleeAttacks.canAct(mc)) return;
        if (MeleeAttacks.charge(me) * 100.0F < minCharge.get()) return;
        // with Jump Crits on, wait for the falling part of a jump unless we're stuck on the ground
        if (jumpCrits.get() && !me.onGround() && me.getDeltaMovement().y > -0.05 && !me.isInWater() && !me.onClimbable()) return;
        EntityHitResult hit = MeleeAttacks.crosshairHit(mc);
        if (hit == null || hit.getEntity() != target) return;
        if (MeleeAttacks.attack(mc, hit)) {
            lastAttackSerial = MeleeAttacks.attackSerial();
            if (wTap.get()) tapTicks = 2;
            aimNoiseYaw = (random.nextFloat() - 0.5F) * 3.0F;
            aimNoisePitch = (random.nextFloat() - 0.5F) * 2.0F;
        }
    }

    private void release() {
        if (!pressing) return;
        pressing = false;
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        for (KeyMapping k : new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keySprint}) k.setDown(false);
        KeyMapping.setAll();   // put back whatever keys you're really holding
    }

    // ---- every frame: smooth aim --------------------------------------------------------------------------------

    private void aim() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        Entity t = target;
        if (me == null || t == null || mc.gui.screen() != null) return;
        float wantYaw = yawTo(me, t) + aimNoiseYaw;
        float wantPitch = pitchTo(me, t) + aimNoisePitch;
        float dYaw = Mth.wrapDegrees(wantYaw - me.getYRot());
        float dPitch = wantPitch - me.getXRot();
        float k = Mth.clamp(aimSpeed.get() / 40.0F, 0.02F, 0.6F);
        float stepYaw = dYaw * k, stepPitch = dPitch * k;
        // never turn faster than a quick human flick
        float max = 6.0F + aimSpeed.get() * 1.6F;
        stepYaw = Mth.clamp(stepYaw, -max, max);
        stepPitch = Mth.clamp(stepPitch, -max, max);
        me.setYRot(me.getYRot() + stepYaw);
        me.setXRot(Mth.clamp(me.getXRot() + stepPitch, -90.0F, 90.0F));
        me.setYHeadRot(me.getYRot());
    }

    private Vec3 aimPoint(Entity t) {
        double h = t.getBbHeight();
        double y = switch (aimAt.get()) {
            case "Head" -> t.getY() + h * 0.85;
            case "Legs" -> t.getY() + h * 0.3;
            default -> t.getY() + h * 0.6;
        };
        return new Vec3(t.getX(), y, t.getZ());
    }

    private static float yawTo(LocalPlayer me, Entity t) {
        double dx = t.getX() - me.getX(), dz = t.getZ() - me.getZ();
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private float pitchTo(LocalPlayer me, Entity t) {
        Vec3 eye = me.getEyePosition(), p = aimPoint(t);
        double dx = p.x - eye.x, dy = p.y - eye.y, dz = p.z - eye.z;
        return (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
    }
}
