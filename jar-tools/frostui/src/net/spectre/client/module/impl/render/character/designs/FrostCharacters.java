// Frost Client (new file, not part of Spectre): winter and Christmas characters for Spectre's 3D Character module,
// built with Spectre's own character kit. frostui/Patch.java adds them to CharacterCatalog's built-in list.
//  Snowman (the Frost mascot), Santa Claus, Elf, Reindeer, Gingerbread Man, Penguin, Polar Bear, Yeti, Nutcracker, Ice Knight
// Model units are Minecraft player-model pixels: feet at y 0, head from y 24 to 32, the face looks toward +z.
package net.spectre.client.module.impl.render.character.designs;

import net.spectre.client.module.impl.render.character.kit.Bone;
import net.spectre.client.module.impl.render.character.kit.Canvas;
import net.spectre.client.module.impl.render.character.kit.CharacterDesign;
import net.spectre.client.module.impl.render.character.kit.Decal;
import net.spectre.client.module.impl.render.character.kit.Motion;
import net.spectre.client.module.impl.render.character.kit.Paint;
import net.spectre.client.module.impl.render.character.kit.Part;
import net.spectre.client.module.impl.render.character.kit.Rig;
import net.spectre.client.module.impl.render.character.kit.Shape;
import net.spectre.client.module.impl.render.character.kit.Shape2D;
import net.spectre.client.module.impl.render.character.kit.Shapes;

public final class FrostCharacters {
    private FrostCharacters() {}

    static final int SNOW = 0xFFF4FBFF, SNOW_SHADE = 0xFFCFE3F2, COAL = 0xFF1A2130, CARROT = 0xFFFF8A2A,
            RED = 0xFFD8303A, RED_DARK = 0xFF8A1A20, GREEN = 0xFF1F8A4C, GREEN_DARK = 0xFF0E4A26, GOLD = 0xFFF5C542,
            SKIN = 0xFFF0C09A, BLACK = 0xFF141418, ICE = 0xFF9EE6FF, ICE_DARK = 0xFF3F94C2;

    // ---------------- shared pieces ----------------

    /** Round cartoon eyes on a front decal. */
    static Decal dotEyes(float y, float z, float w, int iris, float spread) {
        Canvas cv = new Canvas(256, 112);
        for (int side = -1; side <= 1; side += 2) {
            float cx = 128 + side * spread;
            cv.fill(Shape2D.ellipse(cx, 58, 24, 28), 0xFFFFFFFF);
            cv.fill(Shape2D.circle(cx, 62, 16), iris);
            cv.fill(Shape2D.circle(cx, 64, 8), 0xFF0A0606);
            cv.fill(Shape2D.circle(cx - 6, 50, 6), 0xF0FFFFFF);
        }
        return Decal.front(cv, 0, y, z, w, w * 112F / 256F).depth(3.0F, 1.5F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
    }

    /** Simple arms: a sleeve capsule from the shoulder and a hand or mitten. */
    static Part arms(Rig rig, Paint sleeve, Shape cuff, Paint hand) {
        Shape s = Shapes.capsule(-5.9F, 22.6F, 0, -6.1F, 14.2F, 0, 1.95F).paint(sleeve);
        Shape h = Shapes.ellipsoid(-6.1F, 12.6F, 0.2F, 1.45F, 1.5F, 1.45F).paint(hand);
        Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                .shape(cuff == null ? Shapes.union(s, h) : Shapes.union(s, cuff, h)).detail(0.9F);
        rig.part(Bone.LEFT_ARM).mirrorOf(arm);
        return arm;
    }

    /** Simple legs: a trouser capsule and a boot. */
    static Part legs(Rig rig, Paint trouser, Paint boot, float swing) {
        Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                .shape(Shapes.union(
                        Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.2F, 0, 1.95F).paint(trouser),
                        Shapes.ellipsoid(-2.0F, 0.95F, 0.7F, 2.05F, 0.95F, 2.6F).paint(boot)))
                .detail(0.9F).swing(swing, 32.0F);
        rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        return leg;
    }

    // ---------------- Snowman ----------------

    /** The Frost mascot: three snowballs, coal eyes and buttons, a carrot nose, a top hat, a red scarf and stick arms. */
    public static final class Snowman extends CharacterDesign {
        public Snowman() { super("frost_snowman", "Snowman"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF3A5A7A, 0.1F).occlusion(0.3F).flatLight(0.12F);
            Paint snow = Paint.of(SNOW).noise(SNOW_SHADE, 2.2F, 0.2F).grain(0.3F, 0.03F);
            Shape head = Shapes.sphere(0, 28.2F, 0, 3.9F).paint(snow);
            Shape nose = Shapes.cone(0, 27.6F, 3.4F, 0.75F, 0, 27.3F, 7.2F, 0.08F).color(CARROT);
            Shape brim = Shapes.cylinder(0, 31.2F, 0, 4.2F, 0, 31.7F, 0, 4.2F).color(BLACK);
            Shape crown = Shapes.cylinder(0, 31.6F, 0, 2.9F, 0, 35.8F, 0, 2.9F).color(BLACK);
            Shape band = Shapes.cylinder(0, 31.7F, 0, 2.98F, 0, 32.6F, 0, 2.98F).color(RED);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(head, nose, brim, crown, band))
                    .detail(1.2F).resolution(1.1F).decal(face());

            Shape middle = Shapes.sphere(0, 18.6F, 0, 4.5F).paint(snow);
            Shape scarf = Shapes.torus(0, 0, 0, 3.4F, 0.9F).move(0, 23.4F, 0).paint(Paint.of(RED).noise(RED_DARK, 3F, 0.2F));
            Shape buttons = Shapes.union(
                    Shapes.sphere(0, 20.6F, 4.3F, 0.5F).color(COAL),
                    Shapes.sphere(0, 18.4F, 4.5F, 0.5F).color(COAL),
                    Shapes.sphere(0, 16.2F, 4.3F, 0.5F).color(COAL));
            rig.part(Bone.BODY).shape(Shapes.union(middle, scarf, buttons)).detail(1.0F);
            rig.extra("scarf_tail", Bone.BODY).pivot(1.6F, 23.0F, 2.6F)
                    .shape(Shapes.box(1.9F, 20.4F, 3.0F, 0.9F, 2.6F, 0.35F, 0.2F).paint(Paint.of(RED).band(SNOW, 0, 1, 0, 1.4F, 0.35F, 0, 0, 0)))
                    .motion(Motion.hair());

            Paint stick = Paint.of(0xFF6A4428).noise(0xFF3A2414, 2F, 0.3F);
            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-4.2F, 20.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-4.0F, 20.0F, 0, -9.0F, 14.0F, 0, 0.42F).paint(stick),
                            Shapes.capsule(-8.0F, 15.2F, 0, -9.6F, 15.8F, 0.4F, 0.3F).paint(stick),
                            Shapes.capsule(-8.6F, 14.4F, 0, -9.4F, 13.0F, 0.3F, 0.3F).paint(stick)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);

            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.ellipsoid(-2.2F, 6.0F, 0, 3.0F, 6.0F, 4.2F).paint(snow))
                    .detail(0.9F).swing(0.35F, 18.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal face() {
            Canvas cv = new Canvas(256, 200);
            for (int side = -1; side <= 1; side += 2) cv.fill(Shape2D.circle(128 + side * 52, 50, 17), COAL);
            for (int i = -3; i <= 3; i++) {
                float x = 128 + i * 26, y = 150 + i * i * 4.5F;
                cv.fill(Shape2D.circle(x, y, 9), COAL);
            }
            return Decal.front(cv, 0, 27.6F, 3.95F, 6.0F, 4.7F).depth(3.0F, 1.6F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }

    // ---------------- Santa Claus ----------------

    public static final class Santa extends CharacterDesign {
        public Santa() { super("frost_santa", "Santa Claus"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF2A1010, 0.1F).occlusion(0.3F).flatLight(0.1F);
            Paint red = Paint.of(RED).noise(RED_DARK, 2.5F, 0.15F).grain(0.25F, 0.03F);
            Paint fur = Paint.of(SNOW).noise(SNOW_SHADE, 1.6F, 0.35F).grain(0.5F, 0.05F);
            Shape face = Shapes.box(0, 27.8F, 0, 3.6F, 3.8F, 3.6F, 1.7F).color(SKIN);
            Shape nose = Shapes.sphere(0, 27.6F, 3.9F, 0.8F).color(0xFFF08A80);
            Shape beard = Shapes.blend(0.8F,
                    Shapes.ellipsoid(0, 24.6F, 2.6F, 3.6F, 3.4F, 1.8F),
                    Shapes.ellipsoid(0, 26.6F, 3.2F, 2.6F, 0.9F, 1.0F)).paint(fur);
            Shape hat = Shapes.cone(0, 30.8F, -0.2F, 3.9F, -1.8F, 36.0F, -2.6F, 0.4F).paint(red);
            Shape rim = Shapes.torus(0, 0, 0, 3.7F, 0.9F).move(0, 30.9F, -0.1F).paint(fur);
            Shape pom = Shapes.sphere(-1.9F, 36.2F, -2.7F, 1.1F).paint(fur);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(Shapes.blend(0.5F, face, nose), beard, hat, rim, pom))
                    .detail(1.3F).resolution(1.15F).decal(dotEyes(28.6F, 3.7F, 5.4F, 0xFF3A6A9A, 54));

            Shape coat = Shapes.blend(0.8F, Shapes.box(0, 18.0F, 0, 4.1F, 6.0F, 2.4F, 1.0F),
                    Shapes.ellipsoid(0, 17.0F, 1.2F, 3.9F, 4.0F, 2.6F)).paint(red);
            Shape trim = Shapes.box(0, 18.4F, 2.9F, 0.9F, 5.4F, 0.6F, 0.3F).paint(fur);
            Shape hem = Shapes.box(0, 12.6F, 0, 4.4F, 0.8F, 2.9F, 0.4F).paint(fur);
            Shape belt = Shapes.box(0, 15.6F, 0.6F, 4.3F, 0.8F, 3.2F, 0.3F).color(BLACK);
            Shape buckle = Shapes.box(0, 15.6F, 3.8F, 1.0F, 0.85F, 0.25F, 0.1F).color(GOLD);
            rig.part(Bone.BODY).shape(Shapes.union(coat, trim, hem, belt, buckle)).detail(1.1F);

            Shape cuff = Shapes.cylinder(-6.1F, 14.8F, 0, 2.2F, -6.1F, 13.8F, 0, 2.2F).paint(fur);
            arms(rig, red, cuff, Paint.of(0xFFF8F8F8));
            legs(rig, red, Paint.of(BLACK).grain(0.2F, 0.03F), 0.5F);
        }
    }

    // ---------------- Elf ----------------

    public static final class Elf extends CharacterDesign {
        public Elf() { super("frost_elf", "Elf"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(0.92F).outline(0xFF10301C, 0.1F).occlusion(0.3F).flatLight(0.1F);
            Paint green = Paint.of(GREEN).noise(GREEN_DARK, 2.5F, 0.15F).grain(0.25F, 0.03F);
            Shape face = Shapes.box(0, 27.8F, 0, 3.5F, 3.7F, 3.5F, 1.8F).color(SKIN);
            Shape earR = Shapes.cone(-3.3F, 28.2F, 0, 0.9F, -6.4F, 30.4F, -0.6F, 0.1F).color(SKIN);
            Shape earL = Shapes.cone(3.3F, 28.2F, 0, 0.9F, 6.4F, 30.4F, -0.6F, 0.1F).color(SKIN);
            Shape hat = Shapes.cone(0, 30.6F, 0, 3.9F, 2.6F, 37.0F, -3.4F, 0.3F).paint(green);
            Shape band = Shapes.torus(0, 0, 0, 3.7F, 0.6F).move(0, 30.7F, 0).color(RED);
            Shape bell = Shapes.sphere(2.7F, 37.0F, -3.5F, 0.75F).color(GOLD);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(Shapes.blend(0.6F, face, earR, earL), hat, band, bell))
                    .detail(1.3F).resolution(1.15F).decal(dotEyes(28.2F, 3.6F, 5.4F, 0xFF2A8A4A, 54));

            Shape tunic = Shapes.box(0, 18.0F, 0, 3.9F, 6.0F, 2.3F, 1.0F).paint(green);
            Shape collar = Shapes.torus(0, 0, 0, 2.8F, 0.6F).move(0, 23.6F, 0).color(RED);
            Shape belt = Shapes.box(0, 13.6F, 0, 4.1F, 0.6F, 2.5F, 0.3F).color(0xFF3A2414);
            Shape buckle = Shapes.box(0, 13.6F, 2.6F, 0.8F, 0.7F, 0.2F, 0.1F).color(GOLD);
            rig.part(Bone.BODY).shape(Shapes.union(tunic, collar, belt, buckle)).detail(1.1F);

            arms(rig, green, Shapes.cylinder(-6.1F, 14.8F, 0, 2.1F, -6.1F, 14.0F, 0, 2.1F).color(RED), Paint.of(SKIN));
            Paint stripes = Paint.of(RED).band(SNOW, 0, 1, 0, 2.0F, 0.5F, 0, 0, 0);
            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.0F, 0, 1.7F).paint(stripes),
                            Shapes.ellipsoid(-2.0F, 0.9F, 1.2F, 1.8F, 0.9F, 3.0F).paint(green),
                            Shapes.sphere(-2.0F, 2.0F, 4.4F, 0.55F).color(GOLD)))
                    .detail(0.9F).swing(0.6F, 36.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }
    }

    // ---------------- Reindeer ----------------

    public static final class Reindeer extends CharacterDesign {
        public Reindeer() { super("frost_reindeer", "Reindeer"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(0.95F).outline(0xFF2A160A, 0.12F).occlusion(0.3F).flatLight(0.1F);
            Paint fur = Paint.of(0xFF8A5A34).noise(0xFF5A3418, 2.4F, 0.2F).grain(0.25F, 0.04F);
            Paint cream = Paint.of(0xFFE8D2B0).noise(0xFFC8A880, 3F, 0.12F);
            Paint antler = Paint.of(0xFFD8C098).noise(0xFF9A7A50, 2F, 0.25F);
            Shape skull = Shapes.ellipsoid(0, 28.2F, -0.2F, 3.8F, 3.6F, 3.8F).paint(fur);
            Shape muzzle = Shapes.ellipsoid(0, 26.4F, 3.4F, 2.3F, 1.8F, 2.2F).paint(cream);
            Shape nose = Shapes.sphere(0, 27.2F, 5.6F, 1.0F).paint(Paint.of(0xFFFF2A2A).glow());
            Shape earR = Shapes.ellipsoid(-4.0F, 29.6F, -0.6F, 1.6F, 0.7F, 1.0F).paint(fur);
            Shape earL = Shapes.ellipsoid(4.0F, 29.6F, -0.6F, 1.6F, 0.7F, 1.0F).paint(fur);
            Shape antlers = Shapes.union(
                    Shapes.capsule(-1.8F, 31.0F, -1.0F, -3.6F, 36.0F, -1.4F, 0.4F),
                    Shapes.capsule(-3.0F, 34.2F, -1.2F, -5.6F, 35.2F, -1.0F, 0.32F),
                    Shapes.capsule(-3.4F, 35.4F, -1.3F, -2.4F, 37.4F, -1.0F, 0.3F),
                    Shapes.capsule(1.8F, 31.0F, -1.0F, 3.6F, 36.0F, -1.4F, 0.4F),
                    Shapes.capsule(3.0F, 34.2F, -1.2F, 5.6F, 35.2F, -1.0F, 0.32F),
                    Shapes.capsule(3.4F, 35.4F, -1.3F, 2.4F, 37.4F, -1.0F, 0.3F)).paint(antler);
            rig.part(Bone.HEAD).pivot(0, 24, 0)
                    .shape(Shapes.union(Shapes.blend(0.9F, skull, muzzle), nose, earR, earL, antlers))
                    .detail(1.3F).resolution(1.1F).decal(dotEyes(29.4F, 3.6F, 5.6F, 0xFF3A2010, 60));

            Shape torso = Shapes.box(0, 18.2F, 0, 3.7F, 5.9F, 2.3F, 1.4F).paint(fur);
            Shape chest = Shapes.ellipsoid(0, 19.6F, 1.6F, 2.5F, 3.6F, 1.0F).paint(cream);
            Shape collar = Shapes.torus(0, 0, 0, 2.9F, 0.55F).move(0, 23.2F, 0).color(RED);
            Shape bell = Shapes.sphere(0, 22.3F, 2.9F, 0.7F).color(GOLD);
            rig.part(Bone.BODY).shape(Shapes.union(Shapes.blend(0.6F, torso, chest), collar, bell)).detail(1.0F);
            rig.extra("tail", Bone.BODY).pivot(0, 14.0F, -2.2F)
                    .shape(Shapes.ellipsoid(0, 14.6F, -3.0F, 0.9F, 1.2F, 0.8F).paint(cream)).motion(Motion.tail());

            Paint hoof = Paint.of(0xFF2A1A10);
            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-5.6F, 22.4F, 0, -6.0F, 13.6F, 0.1F, 1.6F).paint(fur),
                            Shapes.cylinder(-6.0F, 13.4F, 0.1F, 1.6F, -6.0F, 12.0F, 0.1F, 1.5F).paint(hoof)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);
            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.0F, 0.2F, 1.8F).paint(fur),
                            Shapes.cylinder(-2.0F, 1.8F, 0.3F, 1.8F, -2.0F, 0F, 0.3F, 1.9F).paint(hoof)))
                    .detail(0.9F).swing(0.6F, 35.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }
    }

    // ---------------- Gingerbread Man ----------------

    public static final class Gingerbread extends CharacterDesign {
        public Gingerbread() { super("frost_gingerbread", "Gingerbread Man"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF3A1A08, 0.1F).occlusion(0.25F).flatLight(0.12F);
            Paint dough = Paint.of(0xFFC07A3A).noise(0xFF9A5A26, 3F, 0.15F).grain(0.6F, 0.06F);
            Shape icing = Shapes.torus(0, 0, 0, 1.9F, 0.35F);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.ellipsoid(0, 28.2F, 0, 4.0F, 4.0F, 2.4F).paint(dough))
                    .detail(1.2F).resolution(1.1F).decal(face());
            Shape body = Shapes.box(0, 18.0F, 0, 4.0F, 6.0F, 2.0F, 1.6F).paint(dough);
            Shape gumdrops = Shapes.union(
                    Shapes.sphere(0, 21.0F, 2.0F, 0.75F).color(RED),
                    Shapes.sphere(0, 18.2F, 2.1F, 0.75F).color(0xFF2FA84F),
                    Shapes.sphere(0, 15.4F, 2.0F, 0.75F).color(RED));
            rig.part(Bone.BODY).shape(Shapes.union(body, gumdrops)).detail(1.0F);
            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-5.4F, 22.0F, 0, -6.6F, 13.6F, 0, 1.9F).paint(dough),
                            Shapes.union(icing).rotate(0, 0, 90).move(-6.4F, 15.0F, 0).color(SNOW)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);
            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.1F, 11.6F, 0, -2.3F, 1.6F, 0, 2.0F).paint(dough),
                            Shapes.torus(0, 0, 0, 2.0F, 0.35F).move(-2.3F, 3.0F, 0).color(SNOW)))
                    .detail(0.9F).swing(0.6F, 34.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal face() {
            Canvas cv = new Canvas(256, 200);
            for (int side = -1; side <= 1; side += 2) cv.fill(Shape2D.circle(128 + side * 50, 60, 16), SNOW);
            cv.fill(Shape2D.arc(128, 110, 52, 0.35F, 2.8F, 9), SNOW);
            return Decal.front(cv, 0, 28.0F, 2.45F, 6.0F, 4.7F).depth(3.0F, 1.6F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }

    // ---------------- Penguin ----------------

    public static final class Penguin extends CharacterDesign {
        public Penguin() { super("frost_penguin", "Penguin"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(0.9F).outline(0xFF05060A, 0.1F).occlusion(0.3F).flatLight(0.12F);
            Paint black = Paint.of(0xFF1C2230).noise(0xFF0A0E16, 2F, 0.2F).grain(0.2F, 0.03F);
            Paint white = Paint.of(SNOW).noise(SNOW_SHADE, 2F, 0.15F);
            Shape head = Shapes.sphere(0, 28.0F, 0, 4.0F).paint(black);
            Shape mask = Shapes.ellipsoid(0, 27.6F, 1.8F, 3.0F, 2.6F, 2.4F).paint(white);
            Shape beak = Shapes.cone(0, 27.0F, 3.6F, 0.9F, 0, 26.6F, 6.0F, 0.1F).color(0xFFFFA020);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(Shapes.blend(0.6F, head, mask), beak))
                    .detail(1.2F).resolution(1.1F).decal(dotEyes(28.6F, 4.0F, 5.0F, 0xFF101418, 50));
            Shape body = Shapes.ellipsoid(0, 17.6F, 0, 4.6F, 7.0F, 3.4F).paint(black);
            Shape belly = Shapes.ellipsoid(0, 17.4F, 1.6F, 3.4F, 5.8F, 2.2F).paint(white);
            Shape scarf = Shapes.torus(0, 0, 0, 3.0F, 0.8F).move(0, 23.2F, 0).color(RED);
            rig.part(Bone.BODY).shape(Shapes.union(Shapes.blend(0.5F, body, belly), scarf)).detail(1.0F);
            Part flipper = rig.part(Bone.RIGHT_ARM).pivot(-4.4F, 21.0F, 0)
                    .shape(Shapes.ellipsoid(-5.0F, 17.4F, 0, 0.8F, 4.2F, 1.9F).rotate(0, 0, -12).paint(black)).detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(flipper);
            Part foot = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.0F, 11.0F, 0, -2.0F, 2.0F, 0, 1.6F).paint(black),
                            Shapes.ellipsoid(-2.0F, 0.7F, 1.4F, 2.0F, 0.7F, 3.0F).color(0xFFFFA020)))
                    .detail(0.9F).swing(0.35F, 18.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(foot);
        }
    }

    // ---------------- Polar Bear ----------------

    public static final class PolarBear extends CharacterDesign {
        public PolarBear() { super("frost_polar_bear", "Polar Bear"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF5A6A7A, 0.1F).occlusion(0.35F).flatLight(0.1F);
            Paint fur = Paint.of(0xFFF2F4F2).noise(0xFFD8DCD8, 2.2F, 0.25F).grain(0.5F, 0.05F);
            Shape skull = Shapes.ellipsoid(0, 28.0F, -0.2F, 4.1F, 3.7F, 3.8F).paint(fur);
            Shape muzzle = Shapes.ellipsoid(0, 26.6F, 3.2F, 2.2F, 1.7F, 1.8F).paint(fur);
            Shape nose = Shapes.ellipsoid(0, 27.4F, 4.9F, 0.9F, 0.6F, 0.5F).color(BLACK);
            Shape ears = Shapes.union(Shapes.sphere(-3.0F, 31.2F, -0.4F, 1.2F), Shapes.sphere(3.0F, 31.2F, -0.4F, 1.2F)).paint(fur);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(Shapes.blend(0.9F, skull, muzzle, ears), nose))
                    .detail(1.3F).resolution(1.1F).decal(dotEyes(29.2F, 3.5F, 5.0F, 0xFF101010, 56));
            rig.part(Bone.BODY).shape(Shapes.blend(0.8F, Shapes.box(0, 18.0F, 0, 4.3F, 6.0F, 2.7F, 1.6F),
                    Shapes.ellipsoid(0, 16.8F, 0.8F, 4.2F, 4.2F, 3.0F)).paint(fur)).detail(1.0F);
            Paint pad = Paint.of(0xFF2A2A30);
            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-5.9F, 22.4F, 0, -6.2F, 13.6F, 0.2F, 2.2F).paint(fur),
                            Shapes.ellipsoid(-6.2F, 12.4F, 0.6F, 2.1F, 1.3F, 2.2F).paint(fur),
                            Shapes.sphere(-6.2F, 12.0F, 2.6F, 0.5F).paint(pad)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);
            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.0F, 0.2F, 2.2F).paint(fur),
                            Shapes.ellipsoid(-2.0F, 1.0F, 0.9F, 2.2F, 1.0F, 2.8F).paint(fur)))
                    .detail(0.9F).swing(0.5F, 30.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }
    }

    // ---------------- Yeti ----------------

    public static final class Yeti extends CharacterDesign {
        public Yeti() { super("frost_yeti", "Yeti"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.08F).outline(0xFF4A5A70, 0.1F).occlusion(0.35F).flatLight(0.1F);
            Paint fur = Paint.of(0xFFEFF6FF).noise(0xFFB8CCE0, 1.4F, 0.4F).grain(0.7F, 0.07F);
            Paint face = Paint.of(0xFF6FA8D8).noise(0xFF4A80B0, 2F, 0.2F);
            Shape head = Shapes.sphere(0, 28.4F, -0.4F, 4.2F).roughen(0.35F, 1.6F).paint(fur);
            Shape mask = Shapes.ellipsoid(0, 27.6F, 2.6F, 2.8F, 2.6F, 1.6F).paint(face);
            Shape horns = Shapes.union(
                    Shapes.cone(-3.2F, 31.0F, -0.6F, 0.8F, -5.0F, 34.4F, -1.4F, 0.15F),
                    Shapes.cone(3.2F, 31.0F, -0.6F, 0.8F, 5.0F, 34.4F, -1.4F, 0.15F)).color(0xFFE8E0C8);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(Shapes.blend(0.5F, head, mask), horns))
                    .detail(1.3F).resolution(1.1F).decal(yetiFace());
            rig.part(Bone.BODY).shape(Shapes.box(0, 18.0F, 0, 4.5F, 6.2F, 2.8F, 1.8F).roughen(0.35F, 1.4F).paint(fur)).detail(1.0F);
            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-6.0F, 22.4F, 0, -6.6F, 12.4F, 0.2F, 2.3F).roughen(0.3F, 1.4F).paint(fur),
                            Shapes.ellipsoid(-6.6F, 11.0F, 0.4F, 1.8F, 1.5F, 1.8F).paint(face)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);
            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.0F, 0, 2.2F).roughen(0.3F, 1.4F).paint(fur),
                            Shapes.ellipsoid(-2.0F, 0.9F, 1.4F, 2.4F, 0.9F, 3.4F).paint(face)))
                    .detail(0.9F).swing(0.45F, 28.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal yetiFace() {
            Canvas cv = new Canvas(256, 200);
            for (int side = -1; side <= 1; side += 2) {
                cv.fill(Shape2D.circle(128 + side * 44, 56, 18), 0xFF0A1420);
                cv.fill(Shape2D.circle(128 + side * 44 - 5, 50, 5), 0xF0FFFFFF);
            }
            cv.fill(Shape2D.ellipse(128, 138, 50, 22), 0xFF14202E);
            cv.fill(Shape2D.polygon(96, 120, 108, 120, 102, 136), 0xFFFFFFFF);
            cv.fill(Shape2D.polygon(148, 120, 160, 120, 154, 136), 0xFFFFFFFF);
            return Decal.front(cv, 0, 27.6F, 4.2F, 5.6F, 4.4F).depth(3.0F, 1.6F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }

    // ---------------- Nutcracker ----------------

    public static final class Nutcracker extends CharacterDesign {
        public Nutcracker() { super("frost_nutcracker", "Nutcracker"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF1A0A0A, 0.1F).occlusion(0.3F).flatLight(0.1F);
            Paint red = Paint.of(RED).grain(0.2F, 0.03F);
            Shape face = Shapes.box(0, 27.6F, 0, 3.4F, 3.6F, 3.2F, 0.9F).color(0xFFF2C8A8);
            Shape hat = Shapes.cylinder(0, 30.6F, 0, 3.6F, 0, 37.0F, 0, 3.4F).color(BLACK);
            Shape plume = Shapes.ellipsoid(0, 37.6F, 0, 1.0F, 1.4F, 1.0F).color(GOLD);
            Shape badge = Shapes.sphere(0, 33.4F, 3.5F, 0.9F).color(GOLD);
            Shape moustache = Shapes.ellipsoid(0, 26.4F, 3.2F, 2.6F, 0.6F, 0.6F).color(SNOW);
            Shape beard = Shapes.box(0, 24.6F, 2.6F, 2.6F, 1.2F, 0.8F, 0.4F).color(SNOW);
            Shape nose = Shapes.sphere(0, 27.6F, 3.4F, 0.7F).color(0xFFF0A890);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(face, hat, plume, badge, moustache, beard, nose))
                    .detail(1.3F).resolution(1.15F).decal(dotEyes(29.0F, 3.3F, 5.0F, 0xFF1A3A7A, 50));
            Shape coat = Shapes.box(0, 18.0F, 0, 4.0F, 6.0F, 2.3F, 0.6F).paint(red);
            Shape buttons = Shapes.union(
                    Shapes.sphere(-1.2F, 21.4F, 2.4F, 0.4F), Shapes.sphere(1.2F, 21.4F, 2.4F, 0.4F),
                    Shapes.sphere(-1.2F, 18.4F, 2.4F, 0.4F), Shapes.sphere(1.2F, 18.4F, 2.4F, 0.4F)).color(GOLD);
            Shape sash = Shapes.box(0, 18.0F, 0, 4.2F, 0.6F, 2.5F, 0.3F).rotate(0, 0, 35).color(0xFF2F5BD3);
            Shape belt = Shapes.box(0, 13.4F, 0, 4.1F, 0.6F, 2.4F, 0.2F).color(BLACK);
            rig.part(Bone.BODY).shape(Shapes.union(coat, buttons, sash, belt)).detail(1.1F);
            Shape epaulette = Shapes.ellipsoid(-6.0F, 23.0F, 0, 2.3F, 0.7F, 2.2F).color(GOLD);
            arms(rig, red, epaulette, Paint.of(SNOW));
            legs(rig, Paint.of(0xFF2F5BD3), Paint.of(BLACK), 0.4F);
        }
    }

    // ---------------- Ice Knight ----------------

    public static final class IceKnight extends CharacterDesign {
        public IceKnight() { super("frost_ice_knight", "Ice Knight"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.02F).outline(0xFF0A1E3A, 0.1F).occlusion(0.3F).flatLight(0.08F);
            Paint ice = Paint.of(ICE).noise(ICE_DARK, 1.6F, 0.35F).grain(0.25F, 0.04F);
            Paint steel = Paint.of(0xFF5A7A9A).noise(0xFF2A3A50, 2F, 0.2F);
            Paint glow = Paint.of(0xFF7FE8FF).glow();
            Shape helm = Shapes.box(0, 28.0F, 0, 3.9F, 4.0F, 3.9F, 1.4F).paint(steel);
            Shape slit = Shapes.box(0, 28.6F, 3.8F, 2.6F, 0.4F, 0.3F, 0.1F).paint(glow);
            Shape crest = Shapes.union(
                    Shapes.cone(0, 31.4F, 0, 1.2F, 0, 36.2F, -0.6F, 0.1F),
                    Shapes.cone(-2.0F, 31.4F, 0, 0.8F, -3.2F, 34.6F, -0.4F, 0.1F),
                    Shapes.cone(2.0F, 31.4F, 0, 0.8F, 3.2F, 34.6F, -0.4F, 0.1F)).paint(ice);
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(helm, slit, crest)).detail(1.3F).resolution(1.1F);
            Shape plate = Shapes.box(0, 18.0F, 0, 4.1F, 6.0F, 2.5F, 1.0F).paint(steel);
            Shape gem = Shapes.sphere(0, 20.0F, 2.6F, 0.9F).paint(glow);
            Shape frost = Shapes.box(0, 21.0F, 2.2F, 3.4F, 2.4F, 0.5F, 0.6F).roughen(0.3F, 2.0F).paint(ice);
            rig.part(Bone.BODY).shape(Shapes.union(plate, frost, gem)).detail(1.1F);
            Shape shoulder = Shapes.union(
                    Shapes.ellipsoid(-6.0F, 23.0F, 0, 2.5F, 1.4F, 2.5F).paint(ice),
                    Shapes.cone(-6.4F, 23.8F, 0, 0.7F, -7.8F, 27.0F, 0, 0.08F).paint(ice));
            arms(rig, steel, shoulder, steel);
            legs(rig, steel, ice, 0.5F);
        }
    }
}
