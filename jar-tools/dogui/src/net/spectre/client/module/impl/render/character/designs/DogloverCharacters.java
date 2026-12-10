// Doglover Client (new file, not part of Spectre): extra characters for Spectre's 3D Character module,
// built with Spectre's own character kit. dogui/Patch.java adds them to CharacterCatalog's built-in list.
//  - Dog (golden retriever), Husky and Pug: standing dogs with floppy / pointed / folded ears, a wagging tail and paws
//  - Donald Trump: a cartoon of the president in a navy suit, white shirt and long red tie, with swept blond hair
//  - dog18: Corgi, Dalmatian (3D spot field), Robo Dog (glowing eyes, antenna), Hot Dog, Astronaut, Frog and Alien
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

public final class DogloverCharacters {
    private DogloverCharacters() {}

    enum Ears { FLOPPY, POINTED, FOLDED }

    /** A standing dog; the three breeds only differ in colours, ears, snout and tail. */
    static class Dog extends CharacterDesign {
        final int fur, dark, cream, eye, outline;
        final Ears ears;
        final float snout;
        final boolean mask, curlyTail;

        Dog(String id, String name, int fur, int dark, int cream, int eye, int outline, Ears ears, float snout, boolean mask, boolean curlyTail) {
            super(id, name);
            this.fur = fur; this.dark = dark; this.cream = cream; this.eye = eye; this.outline = outline;
            this.ears = ears; this.snout = snout; this.mask = mask; this.curlyTail = curlyTail;
        }

        Paint furPaint() { return Paint.of(fur).noise(dark, 2.4F, 0.18F).grain(0.25F, 0.04F); }
        Paint creamPaint() { return Paint.of(cream).noise(fur, 3.0F, 0.12F); }

        @Override
        protected void define(Rig rig) {
            rig.scale(0.95F).outline(outline, 0.12F).occlusion(0.3F).flatLight(0.1F);
            Paint f = furPaint(), c = creamPaint();

            // head: round skull, snout, nose, tongue, ears
            float sz = 3.2F + snout * 0.5F;
            Shape skull = Shapes.ellipsoid(0, 28.2F, -0.2F, 4.0F, 3.7F, 3.8F).paint(f);
            Shape muzzle = Shapes.ellipsoid(0, 26.5F, sz, 2.3F, 1.7F, 1.2F + snout).paint(mask ? c : (snout < 0.6F ? Paint.of(dark) : c));
            Shape cheeks = mask ? Shapes.ellipsoid(0, 27.4F, 2.4F, 3.3F, 2.2F, 1.6F).paint(c) : null;
            Shape nose = Shapes.ellipsoid(0, 27.5F, sz + 1.05F + snout, 0.85F, 0.6F, 0.55F).color(0xFF1A1414);
            Shape tongue = Shapes.ellipsoid(0, 25.0F, sz + 0.4F + snout * 0.6F, 0.7F, 0.35F, 0.9F).color(0xFFE86A7A);
            Shape head = cheeks == null ? Shapes.blend(0.9F, skull, muzzle) : Shapes.blend(0.9F, skull, cheeks, muzzle);
            Shape earR, earL;
            switch (ears) {
                case POINTED -> {
                    earR = Shapes.cone(-2.6F, 31.0F, -0.6F, 1.5F, -3.2F, 34.6F, -0.6F, 0.25F).paint(Paint.of(dark));
                    earL = Shapes.cone(2.6F, 31.0F, -0.6F, 1.5F, 3.2F, 34.6F, -0.6F, 0.25F).paint(Paint.of(dark));
                }
                case FOLDED -> {
                    earR = Shapes.ellipsoid(-3.4F, 30.6F, 0.4F, 1.4F, 0.9F, 1.3F).color(dark);
                    earL = Shapes.ellipsoid(3.4F, 30.6F, 0.4F, 1.4F, 0.9F, 1.3F).color(dark);
                }
                default -> {
                    earR = Shapes.ellipsoid(-4.0F, 27.6F, -0.4F, 0.9F, 2.8F, 1.7F).paint(Paint.of(dark).noise(fur, 2.0F, 0.2F));
                    earL = Shapes.ellipsoid(4.0F, 27.6F, -0.4F, 0.9F, 2.8F, 1.7F).paint(Paint.of(dark).noise(fur, 2.0F, 0.2F));
                }
            }
            rig.part(Bone.HEAD).pivot(0, 24, 0)
                    .shape(Shapes.union(head, nose, tongue, earR, earL))
                    .detail(1.3F).resolution(1.1F)
                    .decal(eyeDecal(eye, sz));

            // body with a lighter chest
            Shape torso = Shapes.box(0, 18.2F, 0, 3.7F, 5.9F, 2.3F, 1.4F).paint(f);
            Shape chest = Shapes.ellipsoid(0, 19.6F, 1.6F, 2.5F, 3.6F, 1.0F).paint(c);
            rig.part(Bone.BODY).shape(Shapes.blend(0.6F, torso, chest)).detail(1.0F);

            // wagging tail
            Shape tail = curlyTail
                    ? Shapes.torus(0, 0, 0, 1.3F, 0.55F).move(0, 15.2F, -3.4F).paint(f)
                    : Shapes.cone(0, 14.0F, -2.2F, 0.95F, 0, 17.2F, -6.2F, 0.45F).paint(f);
            rig.extra("tail", Bone.BODY).pivot(0, 14.0F, -2.2F).shape(tail).motion(Motion.tail());

            // front legs as arms, with paws
            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.blend(0.7F,
                            Shapes.capsule(-5.6F, 22.4F, 0, -6.0F, 13.6F, 0.1F, 1.75F).paint(f),
                            Shapes.ellipsoid(-6.0F, 12.6F, 0.4F, 1.9F, 1.3F, 2.0F).paint(c)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);

            // back legs with big paws
            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.blend(0.7F,
                            Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.0F, 0.2F, 1.95F).paint(f),
                            Shapes.ellipsoid(-2.0F, 1.0F, 0.9F, 2.0F, 1.0F, 2.6F).paint(c)))
                    .detail(0.9F).swing(0.6F, 35.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
            extras(rig);
        }

        /** Extra parts for a breed (Robo Dog's antenna). */
        void extras(Rig rig) {}

        Decal eyeDecal(int iris, float sz) { return eyes(iris, sz); }

        static Decal eyes(int iris, float sz) {
            Canvas cv = new Canvas(256, 112);
            for (int side = -1; side <= 1; side += 2) {
                float cx = 128 + side * 62;
                cv.fill(Shape2D.ellipse(cx, 58, 30, 34), 0xFF140E0C);
                cv.fill(Shape2D.circle(cx, 60, 22), iris);
                cv.fill(Shape2D.circle(cx, 62, 12), 0xFF0A0606);
                cv.fill(Shape2D.circle(cx - 9, 46, 8), 0xF0FFFFFF);
                cv.fill(Shape2D.circle(cx + 8, 70, 3.5F), 0xB0FFFFFF);
            }
            return Decal.front(cv, 0, 29.6F, 5.2F, 6.0F, 2.6F).depth(3.0F, 1.5F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }

    public static final class GoldenDog extends Dog {
        public GoldenDog() {
            super("doglover_dog", "Dog", 0xFFD89A4A, 0xFFA8692A, 0xFFF3D9A6, 0xFF5A3418, 0xFF3B220E, Ears.FLOPPY, 1.2F, false, false);
        }
    }

    public static final class Husky extends Dog {
        public Husky() {
            super("doglover_husky", "Husky", 0xFF7D8590, 0xFF3E434C, 0xFFF4F4F2, 0xFF7EC8F2, 0xFF22252B, Ears.POINTED, 1.3F, true, false);
        }
    }

    public static final class Pug extends Dog {
        public Pug() {
            super("doglover_pug", "Pug", 0xFFE3C493, 0xFF2A2220, 0xFFF0DAB0, 0xFF2B1A12, 0xFF2A2220, Ears.FOLDED, 0.2F, false, true);
        }
    }

    /** A cartoon Donald Trump: swept blond hair, navy suit, white shirt and a long red tie. */
    public static final class DonaldTrump extends CharacterDesign {
        static final int SKIN = 0xFFE9A779, HAIR = 0xFFF2D27A, HAIR_DARK = 0xFFD9AE52, SUIT = 0xFF1B2440,
                SHIRT = 0xFFF7F7F4, TIE = 0xFFC8102E, SHOE = 0xFF121212;

        public DonaldTrump() { super("donald_trump", "Donald Trump"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF1B1410, 0.1F).occlusion(0.3F).flatLight(0.08F);
            Paint skin = Paint.of(SKIN).noise(0xFFD98C5E, 2.5F, 0.12F);
            Paint hair = Paint.of(HAIR).noise(HAIR_DARK, 1.8F, 0.35F).grain(0.4F, 0.05F);
            Paint suit = Paint.of(SUIT).grain(0.3F, 0.04F);

            Shape face = Shapes.box(0, 27.8F, 0, 3.7F, 3.9F, 3.7F, 1.7F).paint(skin);
            Shape jowls = Shapes.ellipsoid(0, 25.6F, 1.6F, 3.4F, 1.7F, 2.2F).paint(skin);
            Shape nose = Shapes.ellipsoid(0, 27.7F, 3.9F, 0.65F, 0.95F, 0.6F).paint(skin);
            Shape top = Shapes.ellipsoid(0, 31.4F, -0.4F, 4.2F, 1.5F, 4.1F).paint(hair);
            Shape swoop = Shapes.ellipsoid(0.7F, 31.7F, 2.7F, 3.7F, 1.35F, 1.9F).paint(hair);
            Shape sides = Shapes.union(
                    Shapes.ellipsoid(-3.8F, 29.8F, -0.8F, 0.8F, 1.9F, 3.2F).paint(hair),
                    Shapes.ellipsoid(3.8F, 29.8F, -0.8F, 0.8F, 1.9F, 3.2F).paint(hair));
            Shape back = Shapes.ellipsoid(0, 29.5F, -3.6F, 3.9F, 2.4F, 0.9F).paint(hair);
            Shape hairAll = Shapes.blend(0.6F, top, swoop, sides, back);
            rig.part(Bone.HEAD).pivot(0, 24, 0)
                    .shape(Shapes.union(Shapes.blend(0.8F, face, jowls, nose), hairAll))
                    .detail(1.3F).resolution(1.15F)
                    .decal(face());

            Shape jacket = Shapes.box(0, 18.0F, 0, 4.1F, 6.0F, 2.3F, 0.9F).paint(suit);
            Shape shirt = Shapes.box(0, 21.6F, 2.15F, 1.4F, 2.4F, 0.3F, 0.2F).color(SHIRT);
            Shape collar = Shapes.union(
                    Shapes.box(-0.9F, 23.6F, 2.2F, 0.8F, 0.45F, 0.35F, 0.15F).color(SHIRT),
                    Shapes.box(0.9F, 23.6F, 2.2F, 0.8F, 0.45F, 0.35F, 0.15F).color(SHIRT));
            Shape knot = Shapes.box(0, 23.1F, 2.5F, 0.55F, 0.5F, 0.3F, 0.15F).color(TIE);
            Shape tie = Shapes.box(0, 18.4F, 2.45F, 0.6F, 4.4F, 0.22F, 0.15F).color(TIE);
            Shape tip = Shapes.cone(0, 14.1F, 2.45F, 0.62F, 0, 13.3F, 2.45F, 0.1F).color(TIE);
            Shape pin = Shapes.sphere(-2.6F, 22.2F, 2.35F, 0.3F).color(0xFFB22234);
            rig.part(Bone.BODY).shape(Shapes.union(jacket, shirt, collar, knot, tie, tip, pin)).detail(1.1F);

            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-5.9F, 22.6F, 0, -6.1F, 14.0F, 0, 1.95F).paint(suit),
                            Shapes.cylinder(-6.1F, 13.9F, 0, 1.75F, -6.1F, 13.2F, 0, 1.75F).color(SHIRT),
                            Shapes.ellipsoid(-6.1F, 12.2F, 0.2F, 1.3F, 1.4F, 1.3F).paint(skin)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);

            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.2F, 0, 1.95F).paint(suit),
                            Shapes.ellipsoid(-2.0F, 0.95F, 0.7F, 2.0F, 0.95F, 2.6F).color(SHOE)))
                    .detail(0.9F).swing(0.55F, 32.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal face() {
            Canvas cv = new Canvas(256, 208);
            for (int side = -1; side <= 1; side += 2) {
                float cx = 128 + side * 58;
                cv.fill(Shape2D.ellipse(cx, 48, 34, 20), 0x40FFF3E0);        // pale skin around the eyes
                cv.fill(Shape2D.ellipse(cx, 50, 20, 9), 0xFFFFFFFF);
                cv.fill(Shape2D.circle(cx, 51, 8), 0xFF3A5A7A);
                cv.fill(Shape2D.circle(cx, 51, 4), 0xFF0E0E10);
                cv.fill(Shape2D.ellipse(cx, 22, 30, 6), HAIR_DARK);         // blond brows
            }
            cv.fill(Shape2D.ellipse(128, 176, 30, 11), 0xFFB8625A);        // pursed lips
            cv.fill(Shape2D.ellipse(128, 175, 22, 3), 0xFF6E2E2A);
            return Decal.front(cv, 0, 27.6F, 5.0F, 6.4F, 5.2F).depth(3.0F, 1.6F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }

    // ---------------- dog18: more dogs ----------------

    public static final class Corgi extends Dog {
        public Corgi() {
            super("doglover_corgi", "Corgi", 0xFFE3893A, 0xFFB8612A, 0xFFFFF6EA, 0xFF2B1A10, 0xFF3B200E, Ears.POINTED, 1.0F, true, false);
        }
    }

    /** White with round black spots (a 3D spot field, so the spots wrap around the whole body). */
    public static final class Dalmatian extends Dog {
        public Dalmatian() {
            super("doglover_dalmatian", "Dalmatian", 0xFFF7F5F0, 0xFF1A1A1A, 0xFFFFFFFF, 0xFF3A2414, 0xFF1A1A1A, Ears.FLOPPY, 1.1F, false, false);
        }

        @Override Paint furPaint() { return Paint.field(Dalmatian::spot).grain(0.2F, 0.03F); }

        static int spot(float x, float y, float z) {
            float s = 2.1F;
            int cx = (int) Math.floor(x / s), cy = (int) Math.floor(y / s), cz = (int) Math.floor(z / s);
            int h = cx * 73856093 ^ cy * 19349663 ^ cz * 83492791;
            h ^= h >>> 13; h *= 0x5bd1e995; h ^= h >>> 15;
            if ((h & 3) == 0) return 0xFFF7F5F0;                       // a quarter of the cells have no spot
            float px = (cx + 0.3F + ((h >>> 4) & 255) / 255F * 0.4F) * s;
            float py = (cy + 0.3F + ((h >>> 12) & 255) / 255F * 0.4F) * s;
            float pz = (cz + 0.3F + ((h >>> 20) & 255) / 255F * 0.4F) * s;
            float r = (0.22F + ((h >>> 28) & 3) * 0.03F) * s;
            float dx = x - px, dy = y - py, dz = z - pz;
            return dx * dx + dy * dy + dz * dz < r * r ? 0xFF161616 : 0xFFF7F5F0;
        }
    }

    /** A metal dog with glowing cyan eyes and an antenna with a blinking red tip. */
    public static final class RoboDog extends Dog {
        public RoboDog() {
            super("doglover_robo_dog", "Robo Dog", 0xFFA9B4C2, 0xFF4A5260, 0xFF6A7584, 0xFF35E8FF, 0xFF15181E, Ears.POINTED, 1.0F, false, false);
        }

        @Override Paint furPaint() { return Paint.of(fur).noise(0xFFD5DCE6, 1.4F, 0.22F).grain(0.15F, 0.03F); }
        @Override Paint creamPaint() { return Paint.of(cream).grain(0.2F, 0.03F); }
        @Override Decal eyeDecal(int iris, float sz) { return eyes(iris, sz).glow(); }

        @Override
        void extras(Rig rig) {
            rig.extra("antenna", Bone.HEAD).pivot(0, 31.4F, -0.8F)
                    .shape(Shapes.union(
                            Shapes.capsule(0, 31.4F, -0.8F, 0, 34.6F, -0.8F, 0.22F).color(0xFF4A5260),
                            Shapes.sphere(0, 35.1F, -0.8F, 0.65F).paint(Paint.of(0xFFFF3040).glow())))
                    .motion(Motion.hair());
        }
    }

    // ---------------- dog18: random cool ones ----------------

    /** A walking hot dog: sausage with a mustard zig-zag, bun halves, noodle arms, white gloves and red sneakers. */
    public static final class HotDog extends CharacterDesign {
        static final int SAUSAGE = 0xFFC0503A, SAUSAGE_DARK = 0xFF8A2E1E, BUN = 0xFFE6A85A, BUN_DARK = 0xFFC07A32,
                MUSTARD = 0xFFFFD21A, LIMB = 0xFF2A1A12;

        public HotDog() { super("doglover_hot_dog", "Hot Dog"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF2A140C, 0.1F).occlusion(0.3F).flatLight(0.1F);
            Paint sausage = Paint.of(SAUSAGE).noise(SAUSAGE_DARK, 2.0F, 0.18F).grain(0.2F, 0.03F);
            Paint bun = Paint.of(BUN).noise(BUN_DARK, 2.6F, 0.25F).grain(0.35F, 0.05F);

            Shape top = Shapes.capsule(0, 23.0F, 0, 0, 30.6F, 0, 3.3F).paint(sausage);
            Shape mustard = Shapes.union(                                  // zig-zag lying on the sausage's front, above the face
                    Shapes.capsule(-2.0F, 30.3F, 2.62F, -0.7F, 31.3F, 3.15F, 0.32F).color(MUSTARD),
                    Shapes.capsule(-0.7F, 31.3F, 3.15F, 0.7F, 30.3F, 3.22F, 0.32F).color(MUSTARD),
                    Shapes.capsule(0.7F, 30.3F, 3.22F, 2.0F, 31.3F, 2.52F, 0.32F).color(MUSTARD));
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(top, mustard))
                    .detail(1.2F).resolution(1.1F).decal(face());

            Shape middle = Shapes.capsule(0, 12.6F, 0, 0, 24.0F, 0, 3.0F).paint(sausage);
            Shape bunR = Shapes.ellipsoid(-2.9F, 18.2F, 0, 1.9F, 7.0F, 3.4F).paint(bun);
            Shape bunL = Shapes.ellipsoid(2.9F, 18.2F, 0, 1.9F, 7.0F, 3.4F).paint(bun);
            rig.part(Bone.BODY).shape(Shapes.union(middle, bunR, bunL)).detail(1.0F);

            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 21.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-4.6F, 21.0F, 0, -6.2F, 14.6F, 0.2F, 0.6F).color(LIMB),
                            Shapes.ellipsoid(-6.3F, 13.6F, 0.3F, 1.35F, 1.3F, 1.3F).color(0xFFF8F8F8)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);

            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.8F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-1.8F, 11.8F, 0, -1.8F, 2.4F, 0, 0.65F).color(LIMB),
                            Shapes.ellipsoid(-1.8F, 1.1F, 0.8F, 1.7F, 1.1F, 2.5F).color(0xFFE0303A),
                            Shapes.ellipsoid(-1.8F, 0.4F, 0.8F, 1.75F, 0.4F, 2.55F).color(0xFFF8F8F8)))
                    .detail(0.9F).swing(0.6F, 38.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal face() {
            Canvas cv = new Canvas(256, 160);
            for (int side = -1; side <= 1; side += 2) {
                float cx = 128 + side * 50;
                cv.fill(Shape2D.circle(cx, 52, 26), 0xFFFFFFFF);
                cv.fill(Shape2D.circle(cx + 4, 56, 13), 0xFF140C0A);
                cv.fill(Shape2D.circle(cx - 2, 49, 5), 0xFFFFFFFF);
            }
            cv.fill(Shape2D.ellipse(128, 104, 46, 30).subtract(Shape2D.ellipse(128, 88, 52, 28)), 0xFF3A0E0A);
            cv.fill(Shape2D.ellipse(128, 124, 18, 8), 0xFFE86A7A);
            return Decal.front(cv, 0, 27.1F, 5.0F, 6.0F, 3.75F).depth(3.0F, 1.6F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }

    /** A space suit with a dark glass visor (glowing eyes inside), a backpack, a control panel and an antenna. */
    public static final class Astronaut extends CharacterDesign {
        static final int SUIT = 0xFFF2F4F7, SUIT_DARK = 0xFFC9CED6, GREY = 0xFF8D96A3, VISOR = 0xFF141E40, ORANGE = 0xFFFF7A1A;

        public Astronaut() { super("doglover_astronaut", "Astronaut"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF1A1E26, 0.1F).occlusion(0.3F).flatLight(0.1F);
            Paint suit = Paint.of(SUIT).noise(SUIT_DARK, 2.2F, 0.15F).grain(0.25F, 0.03F);

            Shape helmet = Shapes.sphere(0, 28.2F, 0, 4.6F).paint(suit);
            Shape visor = Shapes.ellipsoid(0, 28.0F, 2.8F, 3.4F, 2.6F, 2.1F).color(VISOR);
            Shape ring = Shapes.torus(0, 0, 0, 3.3F, 0.55F).move(0, 23.9F, 0).color(GREY);
            Shape antenna = Shapes.union(
                    Shapes.capsule(3.4F, 30.6F, -1.2F, 4.1F, 34.2F, -1.2F, 0.2F).color(GREY),
                    Shapes.sphere(4.15F, 34.6F, -1.2F, 0.5F).paint(Paint.of(0xFFFF3040).glow()));
            rig.part(Bone.HEAD).pivot(0, 24, 0).shape(Shapes.union(helmet, visor, ring, antenna))
                    .detail(1.2F).resolution(1.1F).decal(visorDecal());

            Shape torso = Shapes.box(0, 18.0F, 0, 3.9F, 6.0F, 2.4F, 1.2F).paint(suit);
            Shape panel = Shapes.box(0, 20.2F, 2.45F, 1.7F, 1.4F, 0.3F, 0.2F).color(GREY);
            Shape lights = Shapes.union(
                    Shapes.sphere(-0.9F, 20.5F, 2.8F, 0.32F).paint(Paint.of(0xFFFF3040).glow()),
                    Shapes.sphere(0, 20.5F, 2.8F, 0.32F).paint(Paint.of(0xFF40FF70).glow()),
                    Shapes.sphere(0.9F, 20.5F, 2.8F, 0.32F).paint(Paint.of(0xFF40B0FF).glow()));
            Shape patch = Shapes.box(2.4F, 22.4F, 2.45F, 0.8F, 0.5F, 0.2F, 0.1F).color(ORANGE);
            Shape pack = Shapes.box(0, 19.0F, -3.4F, 3.2F, 4.4F, 1.4F, 0.6F).paint(Paint.of(SUIT_DARK).grain(0.2F, 0.03F));
            Shape belt = Shapes.box(0, 12.9F, 0, 4.0F, 0.5F, 2.5F, 0.3F).color(GREY);
            rig.part(Bone.BODY).shape(Shapes.union(torso, panel, lights, patch, pack, belt)).detail(1.1F);

            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-5.9F, 22.6F, 0, -6.1F, 14.4F, 0, 2.0F).paint(suit),
                            Shapes.cylinder(-6.1F, 14.6F, 0, 2.05F, -6.1F, 13.9F, 0, 2.05F).color(ORANGE),
                            Shapes.ellipsoid(-6.1F, 12.6F, 0.2F, 1.6F, 1.5F, 1.6F).color(GREY)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);

            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.9F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.0F, 11.6F, 0, -2.0F, 2.6F, 0, 2.05F).paint(suit),
                            Shapes.ellipsoid(-2.0F, 1.2F, 0.6F, 2.15F, 1.2F, 2.7F).color(GREY)))
                    .detail(0.9F).swing(0.5F, 30.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal visorDecal() {
            Canvas cv = new Canvas(256, 192);
            for (int side = -1; side <= 1; side += 2) {
                float cx = 128 + side * 46;
                cv.fill(Shape2D.ellipse(cx, 100, 22, 30), 0x6035E8FF);
                cv.fill(Shape2D.ellipse(cx, 100, 12, 18), 0xFF9CF6FF);
            }
            cv.fill(Shape2D.ellipse(70, 40, 40, 12), 0xB0FFFFFF);          // glass reflection
            cv.fill(Shape2D.circle(200, 150, 8), 0x90FFFFFF);
            return Decal.front(cv, 0, 28.0F, 6.0F, 6.6F, 5.0F).depth(3.0F, 1.6F).maxAngle(65.0F).glow().flatLight(1.0F).occlusion(0.0F);
        }
    }

    /** A big-eyed green frog with a wide smile, a pale belly and huge flat feet. */
    public static final class Frog extends CharacterDesign {
        static final int GREEN = 0xFF5DBB3F, GREEN_DARK = 0xFF3B8A2A, BELLY = 0xFFE4EEB0;

        public Frog() { super("doglover_frog", "Frog"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(1.0F).outline(0xFF173A12, 0.11F).occlusion(0.3F).flatLight(0.1F);
            Paint skin = Paint.of(GREEN).noise(GREEN_DARK, 2.2F, 0.22F).grain(0.25F, 0.04F);

            Shape head = Shapes.ellipsoid(0, 27.4F, 0.3F, 4.6F, 3.2F, 4.0F).paint(skin);
            Shape bulbs = Shapes.union(
                    Shapes.sphere(-2.3F, 30.2F, 1.0F, 1.6F).paint(skin),
                    Shapes.sphere(2.3F, 30.2F, 1.0F, 1.6F).paint(skin));
            Shape whites = Shapes.union(
                    Shapes.sphere(-2.3F, 30.5F, 1.9F, 1.15F).color(0xFFFFFFFF),
                    Shapes.sphere(2.3F, 30.5F, 1.9F, 1.15F).color(0xFFFFFFFF));
            Shape pupils = Shapes.union(
                    Shapes.sphere(-2.3F, 30.6F, 2.85F, 0.55F).color(0xFF101010),
                    Shapes.sphere(2.3F, 30.6F, 2.85F, 0.55F).color(0xFF101010));
            Shape cheeks = Shapes.union(
                    Shapes.ellipsoid(-3.2F, 26.4F, 3.0F, 0.8F, 0.5F, 0.4F).color(0xFFFF8FA8),
                    Shapes.ellipsoid(3.2F, 26.4F, 3.0F, 0.8F, 0.5F, 0.4F).color(0xFFFF8FA8));
            rig.part(Bone.HEAD).pivot(0, 24, 0)
                    .shape(Shapes.union(Shapes.blend(0.8F, head, bulbs), whites, pupils, cheeks))
                    .detail(1.25F).resolution(1.1F).decal(smile());

            Shape torso = Shapes.ellipsoid(0, 18.4F, 0, 4.0F, 6.0F, 2.8F).paint(skin);
            Shape belly = Shapes.ellipsoid(0, 18.0F, 1.6F, 3.0F, 4.6F, 1.4F).color(BELLY);
            rig.part(Bone.BODY).shape(Shapes.blend(0.6F, torso, belly)).detail(1.0F);

            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-5.0F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-5.2F, 22.0F, 0, -6.0F, 14.0F, 0.3F, 1.3F).paint(skin),
                            Shapes.ellipsoid(-6.1F, 13.0F, 0.6F, 1.7F, 0.8F, 1.6F).paint(skin)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);

            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-2.0F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-2.2F, 11.8F, 0, -2.2F, 1.8F, 0, 1.7F).paint(skin),
                            Shapes.ellipsoid(-2.3F, 0.6F, 1.5F, 2.4F, 0.6F, 3.2F).paint(skin)))
                    .detail(0.9F).swing(0.6F, 34.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal smile() {
            Canvas cv = new Canvas(256, 96);
            cv.fill(Shape2D.ellipse(128, 40, 104, 34).subtract(Shape2D.ellipse(128, 26, 112, 32)), 0xFF173A12);
            return Decal.front(cv, 0, 25.9F, 5.5F, 8.0F, 3.0F).depth(3.0F, 1.6F).maxAngle(75.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }

    /** A little green alien: big head, huge black eyes, glowing antennae and a silver suit with a glowing core. */
    public static final class Alien extends CharacterDesign {
        static final int SKIN = 0xFF8BE07A, SKIN_DARK = 0xFF55A84A, SUIT = 0xFFB8C0CC, SUIT_DARK = 0xFF6E7684, GLOW = 0xFFB8FF6A;

        public Alien() { super("doglover_alien", "Alien"); }

        @Override
        protected void define(Rig rig) {
            rig.scale(0.98F).outline(0xFF16301A, 0.11F).occlusion(0.3F).flatLight(0.1F);
            Paint skin = Paint.of(SKIN).noise(SKIN_DARK, 2.4F, 0.18F).grain(0.2F, 0.03F);
            Paint suit = Paint.of(SUIT).noise(0xFFE4E9F0, 1.6F, 0.2F).grain(0.15F, 0.03F);

            Shape dome = Shapes.ellipsoid(0, 29.0F, 0, 4.2F, 4.2F, 3.8F).paint(skin);
            Shape chin = Shapes.ellipsoid(0, 25.6F, 0.9F, 2.0F, 1.6F, 2.1F).paint(skin);
            Shape antennae = Shapes.union(
                    Shapes.capsule(-1.4F, 32.6F, -0.3F, -2.7F, 35.6F, -0.3F, 0.22F).paint(skin),
                    Shapes.capsule(1.4F, 32.6F, -0.3F, 2.7F, 35.6F, -0.3F, 0.22F).paint(skin),
                    Shapes.sphere(-2.8F, 36.0F, -0.3F, 0.6F).paint(Paint.of(GLOW).glow()),
                    Shapes.sphere(2.8F, 36.0F, -0.3F, 0.6F).paint(Paint.of(GLOW).glow()));
            rig.part(Bone.HEAD).pivot(0, 24, 0)
                    .shape(Shapes.union(Shapes.blend(1.2F, dome, chin), antennae))
                    .detail(1.25F).resolution(1.1F).decal(eyes());

            Shape torso = Shapes.box(0, 18.0F, 0, 3.4F, 6.0F, 2.0F, 1.3F).paint(suit);
            Shape collar = Shapes.torus(0, 0, 0, 1.8F, 0.45F).move(0, 24.0F, 0).color(SUIT_DARK);
            Shape core = Shapes.sphere(0, 20.4F, 1.95F, 0.85F).paint(Paint.of(GLOW).glow());
            Shape stripe = Shapes.box(0, 16.0F, 2.0F, 3.0F, 0.3F, 0.15F, 0.1F).color(SUIT_DARK);
            rig.part(Bone.BODY).shape(Shapes.union(torso, collar, core, stripe)).detail(1.0F);

            Part arm = rig.part(Bone.RIGHT_ARM).pivot(-4.6F, 22.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-5.0F, 22.2F, 0, -5.7F, 14.4F, 0, 1.45F).paint(suit),
                            Shapes.ellipsoid(-5.8F, 13.2F, 0.2F, 1.2F, 1.4F, 1.1F).paint(skin)))
                    .detail(0.9F);
            rig.part(Bone.LEFT_ARM).mirrorOf(arm);

            Part leg = rig.part(Bone.RIGHT_LEG).pivot(-1.8F, 12.0F, 0)
                    .shape(Shapes.union(
                            Shapes.capsule(-1.8F, 11.8F, 0, -1.8F, 2.4F, 0, 1.6F).paint(suit),
                            Shapes.ellipsoid(-1.8F, 1.0F, 0.6F, 1.7F, 1.0F, 2.3F).color(SUIT_DARK)))
                    .detail(0.9F).swing(0.55F, 32.0F);
            rig.part(Bone.LEFT_LEG).mirrorOf(leg);
        }

        private static Decal eyes() {
            Canvas cv = new Canvas(256, 144);
            for (int side = -1; side <= 1; side += 2) {
                float cx = 128 + side * 58;
                cv.fill(Shape2D.ellipse(cx, 64, 40, 26), 0xFF0A0A10);
                cv.fill(Shape2D.ellipse(cx - side * 10, 50, 10, 6), 0xD0FFFFFF);
                cv.fill(Shape2D.circle(cx + side * 12, 76, 4), 0x90FFFFFF);
            }
            cv.fill(Shape2D.ellipse(128, 132, 16, 3), 0xFF2E5A28);
            return Decal.front(cv, 0, 27.6F, 5.5F, 7.2F, 4.0F).depth(3.0F, 1.6F).maxAngle(70.0F).flatLight(1.0F).occlusion(0.0F);
        }
    }
}