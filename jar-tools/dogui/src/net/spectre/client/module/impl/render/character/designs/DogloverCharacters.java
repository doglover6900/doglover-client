// Doglover Client (new file, not part of Spectre): extra characters for Spectre's 3D Character module,
// built with Spectre's own character kit. dogui/Patch.java adds them to CharacterCatalog's built-in list.
//  - Dog (golden retriever), Husky and Pug: standing dogs with floppy / pointed / folded ears, a wagging tail and paws
//  - Donald Trump: a cartoon of the president in a navy suit, white shirt and long red tie, with swept blond hair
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
                    .decal(eyes(eye, sz));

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
        }

        private static Decal eyes(int iris, float sz) {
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
}
