// Frost Client (new file, not part of Spectre): the "Pet" module.
// A pet that follows you around. It is a client-only copy of a normal Minecraft animal (polar bear, snow golem, wolf, cat, fox, parrot...)
// that only exists on your screen: the server and other players never see it, and it can't be hit, pushed or clicked.
package net.spectre.client.module.impl.render;

import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.module.setting.StringSetting;

public final class PetModule extends ClientModule {
    /** Entity id of the pet; negative so it can never clash with a real entity from the server. */
    public static final int PET_ID = -1_337_420;

    static final String[] TYPES = {"Polar Bear", "Snow Golem", "Wolf", "Cat", "Fox", "Parrot", "Bee", "Allay", "Axolotl", "Frog", "Rabbit", "Pig",
            "Chicken", "Panda", "Armadillo", "Copper Golem", "Turtle", "Sniffer"};
    static final String[] WOLF_COATS = {"Pale", "Woods", "Ashen", "Black", "Chestnut", "Rusty", "Spotted", "Striped", "Snowy"};
    static final String[] CAT_COATS = {"Tabby", "Black", "Red", "Siamese", "British Shorthair", "Calico", "Persian", "Ragdoll",
            "White", "Jellie", "All Black"};
    static final String[] COLLARS = {"Red", "Orange", "Yellow", "Lime", "Green", "Cyan", "Light Blue", "Blue", "Purple",
            "Magenta", "Pink", "White", "Light Gray", "Gray", "Black", "Brown"};

    static volatile PetModule active;

    private final ModeSetting type = addSetting("pet-type", new ModeSetting("Pet", "Polar Bear", TYPES));
    private final ModeSetting wolfCoat = addSetting("pet-wolf-coat", new ModeSetting("Wolf Coat", "Pale", WOLF_COATS));
    private final ModeSetting catCoat = addSetting("pet-cat-coat", new ModeSetting("Cat Coat", "Tabby", CAT_COATS));
    private final ModeSetting collar = addSetting("pet-collar", new ModeSetting("Collar", "Red", COLLARS));
    private final BooleanSetting baby = addSetting("pet-baby", new BooleanSetting("Baby", true));
    private final StringSetting name = addSetting("pet-name", new StringSetting("Name", "Buddy"));
    private final BooleanSetting showName = addSetting("pet-show-name", new BooleanSetting("Show Name", true));
    private final NumberSetting distance = addSetting("pet-distance", new NumberSetting("Distance", 2.5f, 1.5f, 6.0f).step(0.5f));
    private final BooleanSetting sit = addSetting("pet-sit", new BooleanSetting("Sit When Still", true));

    private LivingEntity pet;
    private boolean dirty = true;
    private int stillTicks;
    private String shownName = "";
    /** Set when the pet code hits an error (for example a Minecraft version with different methods): the pet is removed instead of crashing the game. */
    private volatile boolean broken;
    /** Where you were last pet tick (for your speed). */
    private double lastX = Double.NaN, lastZ = Double.NaN;

    public PetModule() {
        super("pet", "Pet", "A pet that follows you around. Pick a polar bear, snow golem, wolf, cat, fox and more. Only you see it.", ModuleCategory.VISUALS);
        wolfCoat.visibleWhen(() -> type.is("Wolf"));
        catCoat.visibleWhen(() -> type.is("Cat"));
        collar.visibleWhen(() -> type.is("Wolf") || type.is("Cat"));
        Runnable respawn = () -> dirty = true;
        type.onChange(respawn); wolfCoat.onChange(respawn); catCoat.onChange(respawn); collar.onChange(respawn); baby.onChange(respawn);
    }

    @Override
    protected void onEnable() {
        active = this; dirty = true; broken = false;
        on(TickEvent.TYPE, e -> tick());
    }

    @Override
    protected void onDisable() {
        active = null;
        despawn();
    }

    private void tick() {
        if (broken) { if (pet != null) despawn(); return; }
        try {
            tickPet();
        } catch (Throwable t) {
            System.err.println("[Frost] Pet stopped after an error: " + t);
            broken = true;
            try { despawn(); } catch (Throwable ignored) { pet = null; }
        }
    }

    private void tickPet() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) { pet = null; return; }
        if (dirty || pet == null || pet.isRemoved() || pet.level() != level || level.getEntity(PET_ID) != pet) spawn(mc, level);
        if (pet == null) return;
        String n = name.get() == null ? "" : name.get().trim();
        boolean show = showName.get() && !n.isEmpty();
        if (!n.equals(shownName)) { pet.setCustomName(n.isEmpty() ? null : Component.literal(n)); shownName = n; }
        if (pet.isCustomNameVisible() != show) pet.setCustomNameVisible(show);
    }

    private void despawn() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(PET_ID) != null) mc.level.removeEntity(PET_ID, Entity.RemovalReason.DISCARDED);
        pet = null;
    }

    private void spawn(Minecraft mc, ClientLevel level) {
        despawn();
        dirty = false;
        LivingEntity e;
        try {
            e = make(type.get(), level);
        } catch (RuntimeException ex) {
            System.err.println("[Frost] Pet could not create a " + type.get() + ": " + ex);
            return;
        }
        Player p = mc.player;
        double yaw = Math.toRadians(p.getYRot());
        double x = p.getX() + Math.sin(yaw) * 1.5, z = p.getZ() - Math.cos(yaw) * 1.5;   // just behind you
        e.setId(PET_ID);
        e.setPos(x, flies(e) ? p.getY() + 1.4 : groundY(level, x, p.getY(), z, 7), z);
        e.setOldPosAndRot();
        e.setSilent(true);
        if (e instanceof AgeableMob a) a.setBaby(baby.get());
        if (e instanceof TamableAnimal t) { t.setTame(true, false); t.setOwner(p); }
        if (e instanceof Wolf w) { variant(w, Registries.WOLF_VARIANT, "wolf", wolfCoat.get()); collar(w, Wolf.class); }
        if (e instanceof Cat c) { variant(c, Registries.CAT_VARIANT, "cat", catCoat.get()); collar(c, Cat.class); }
        shownName = "";
        stillTicks = 0;
        level.addEntity(e);
        pet = e;
    }

    /** A client-only animal that can't be clicked, hit or pushed and moves itself after its own tick. */
    private static LivingEntity make(String type, Level level) {
        return switch (type) {
            case "Cat" -> new Cat(EntityTypes.CAT, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Fox" -> new Fox(EntityTypes.FOX, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Parrot" -> new Parrot(EntityTypes.PARROT, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Bee" -> new Bee(EntityTypes.BEE, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Allay" -> new Allay(EntityTypes.ALLAY, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Axolotl" -> new Axolotl(EntityTypes.AXOLOTL, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Frog" -> new Frog(EntityTypes.FROG, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Rabbit" -> new Rabbit(EntityTypes.RABBIT, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Pig" -> new Pig(EntityTypes.PIG, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Chicken" -> new Chicken(EntityTypes.CHICKEN, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Panda" -> new Panda(EntityTypes.PANDA, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Armadillo" -> new Armadillo(EntityTypes.ARMADILLO, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Copper Golem" -> new CopperGolem(EntityTypes.COPPER_GOLEM, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Turtle" -> new Turtle(EntityTypes.TURTLE, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Sniffer" -> new Sniffer(EntityTypes.SNIFFER, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Snow Golem" -> new SnowGolem(EntityTypes.SNOW_GOLEM, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            case "Wolf" -> new Wolf(EntityTypes.WOLF, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            default -> new PolarBear(EntityTypes.POLAR_BEAR, level) {
                @Override public void tick() { super.tick(); follow(this); }
                @Override public boolean isPickable() { return false; }
                @Override public boolean isPushable() { return false; }
            };
        };
    }

    static boolean flies(Entity e) { return e instanceof Parrot || e instanceof Bee || e instanceof Allay; }

    /** Runs at the end of the pet's own tick (after the game saved its old position, so movement is drawn smoothly). */
    static void follow(LivingEntity e) {
        PetModule m = active;
        if (m == null || m.broken) return;
        try {
            step(m, e);
        } catch (Throwable t) {
            m.broken = true;
            System.err.println("[Frost] Pet stopped after an error: " + t);
        }
    }

    private static void step(PetModule m, LivingEntity e) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (m == null || p == null || e.getId() != PET_ID) return;
        boolean fly = flies(e);
        double dx = p.getX() - e.getX(), dz = p.getZ() - e.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        float keep = m.distance.get();
        if (d > 64 || Math.abs(p.getY() - e.getY()) > 16) {               // really far behind (teleport, nether portal...): pop back next to you
            double yaw = Math.toRadians(p.getYRot());
            double x = p.getX() + Math.sin(yaw) * keep, z = p.getZ() - Math.cos(yaw) * keep;
            e.setPos(x, fly ? p.getY() + 1.4 : groundY(e.level(), x, p.getY(), z, 7), z);
            e.setOldPosAndRot();
            return;
        }
        // run at your own speed plus a catch-up push, so it keeps up with sprinting, horses, boats on ice and elytra
        // your speed from where you were last tick (works for teleports from the server too, where the game's own old position isn't kept)
        double yourSpeed = 0;
        if (!Double.isNaN(m.lastX)) { double mx = p.getX() - m.lastX, mz = p.getZ() - m.lastZ; yourSpeed = Math.sqrt(mx * mx + mz * mz); if (yourSpeed > 10) yourSpeed = 0; }
        m.lastX = p.getX(); m.lastZ = p.getZ();
        double speed = d > keep ? Math.min(Math.min(8.0, d - keep), Math.max(0.12, yourSpeed + (d - keep) * 0.35)) : 0;
        double nx = e.getX(), nz = e.getZ();
        if (speed > 0) { nx += dx / d * speed; nz += dz / d * speed; }
        double ty = fly ? p.getY() + 1.3 + 0.15 * Math.sin(e.tickCount * 0.15) : groundY(e.level(), nx, Math.max(p.getY(), e.getY()), nz, 7 + (int) Math.ceil(Math.abs(p.getY() - e.getY())));
        double climb = Math.max(fly ? 0.25 : 0.7, speed);     // faster pets may also climb and drop faster
        double ny = e.getY() + Mth.clamp(ty - e.getY(), -climb, climb);
        e.setPos(nx, ny, nz);
        e.setOnGround(!fly);

        boolean moving = speed > 0.01;
        float toPlayer = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float body = moving ? toPlayer : e.getYRot();
        e.setYRot(Mth.rotLerp(0.35f, e.getYRot(), body));
        e.yBodyRot = e.getYRot();
        e.setYHeadRot(Mth.rotLerp(0.3f, e.getYHeadRot(), toPlayer));
        e.calculateEntityAnimation(fly);

        double pv = p.getDeltaMovement().horizontalDistanceSqr();
        m.stillTicks = moving || pv > 1.0e-4 ? 0 : m.stillTicks + 1;
        boolean sitting = m.sit.get() && m.stillTicks > 40;
        if (e instanceof TamableAnimal t && t.isInSittingPose() != sitting) t.setInSittingPose(sitting);
        if (e instanceof Fox f && f.isSitting() != sitting) f.setSitting(sitting);
        if (e instanceof Panda pa && pa.isSitting() != sitting) pa.sit(sitting);
    }

    /** Top of the first solid block at or below y + 1 (up to {@code depth} blocks down), or y if there is none. */
    static double groundY(Level level, double x, double y, double z, int depth) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y) + 1, Mth.floor(z));
        for (int i = 0; i < depth; i++, pos.move(Direction.DOWN)) {
            VoxelShape s = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!s.isEmpty()) {
                double top = pos.getY() + s.max(Direction.Axis.Y);
                if (top <= y + 1.05) return top;
            }
        }
        return y;
    }

    // ---- coat and collar (the game keeps these setters private) ----

    private static <T> void variant(Entity e, ResourceKey<? extends net.minecraft.core.Registry<T>> registry, String what, String coat) {
        try {
            ResourceKey<T> key = ResourceKey.create(registry, Identifier.withDefaultNamespace(coat.toLowerCase(Locale.ROOT).replace(' ', '_')));
            Holder<T> holder = e.level().registryAccess().lookupOrThrow(registry).get(key).orElse(null);
            if (holder == null) return;
            Method m = e.getClass().getSuperclass().getDeclaredMethod("setVariant", Holder.class);
            m.setAccessible(true);
            m.invoke(e, holder);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            System.err.println("[Frost] Pet could not set the " + what + " coat: " + ex);
        }
    }

    private void collar(Entity e, Class<?> owner) {
        try {
            DyeColor color = DyeColor.valueOf(collar.get().toUpperCase(Locale.ROOT).replace(' ', '_'));
            Method m = owner.getDeclaredMethod("setCollarColor", DyeColor.class);
            m.setAccessible(true);
            m.invoke(e, color);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            System.err.println("[Frost] Pet could not set the collar: " + ex);
        }
    }
}
