package zelesta.topka.other.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.other.utils.render.MainMenuShaderRenderer;

@Environment(EnvType.CLIENT)
public final class MenuLetters {
    public static final int COUNT = 7;
    private static final float STAGE_DEPTH = 14.0F;
    private static final float WORD_WIDTH_FRACTION = 0.6F;
    private static final float STAGE_MARGIN = 6.5F;
    private static final float SCREEN_EDGE_MARGIN = 1.6F;
    private static final float PLAYER_CLEARANCE = 0.55F;
    private static final float[] PERCH_OFFSETS_X = new float[]{0.0F, 0.0F, -0.3F, 0.0F, 0.0F, 0.0F, 0.0F};
    private static final float[] PERCH_OFFSETS_Y = new float[]{0.82F, 0.82F, 0.82F, 0.82F, 0.82F, 0.82F, 0.82F};
    private static final float STAGE_HEIGHT_RANGE = 2.0F;
    private static final float DROP_STAGGER_SECONDS = 0.08F;
    private static final float COLLISION_SPIN_DAMPING = 0.9F;
    private static final float LETTER_SPACING = 1.15F;
    private static final float MAX_LETTER_SCALE = 1.7F;
    private static final float GRAVITY = 20.0F;
    private static final float FREE_TIMEOUT_SECONDS = 30.0F;
    private static final float BOUNCE_RESTITUTION = 0.35F;
    private static final float GROUND_FRICTION = 0.6F;
    private static final float MAX_THROW_SPEED = 45.0F;
    private static final float MAX_DEPTH_DRIFT = 0.3F;
    private static final float PLANE_PULL_RATE = 10.0F;
    private static final float HOME_SNAP_RATE = 12.0F;
    private static final float BOUNDS_PADDING = 0.15F;
    private static final float[] LETTER_HALF_WIDTHS = new float[]{0.52F, 0.5F, 0.46F, 0.5F, 0.5F, 0.54F, 0.58F};
    private static final float LETTER_HALF_HEIGHT = 0.82F;
    private static final float LETTER_HALF_DEPTH = 0.2F;
    private static final float AIR_DRAG = 0.08F;
    private static final float WATER_DRAG = 2.5F;
    private static final float WATER_SPIN_DRAG = 1.8F;
    private static final float SPLASH_DAMPING = 0.45F;
    private static final float RETURN_ARC_FACTOR = 0.3F;
    private static final float BOUNCE_SPEED_THRESHOLD = 2.5F;
    private static final float GROUND_AIR_TIME = 0.08F;
    private final Particle[] particles = new Particle[7];
    private final Callback callback;
    private final Vector3f cameraPosition = new Vector3f();
    private final Vector3f grabOffset = new Vector3f();
    private final Matrix3f rotationMatrix = new Matrix3f();
    private final Vector3f rotationColumn = new Vector3f();
    private MainMenuShaderRenderer.Biome biome = MainMenuShaderRenderer.Biome.PLAINS;
    private int heldIndex = -1;
    private float heldDepth;
    private float tanHalfFov = 0.7F;
    private float aspectRatio = 1.7777778F;
    private float cameraPitch;
    private MainMenuShaderRenderer.Stage stage = new MainMenuShaderRenderer.Stage(0.0F, 0.0F, 0.0F, 0.0F);
    private float wordHalfWidth;

    public MenuLetters(Callback callback) {
        this.callback = callback;

        for (int i = 0; i < 7; i++) {
            this.particles[i] = new Particle(new Vector3f(LETTER_HALF_WIDTHS[i], 0.82F, 0.2F));
        }
    }

    public void layout(
        MainMenuShaderRenderer.Biome biome, float f, float f2, float f3, float cameraPitch, float tanHalfFov, float aspectRatio, float f7, boolean flag
    ) {
        this.biome = biome;
        this.cameraPosition.set(f, f2, f3);
        this.cameraPitch = cameraPitch;
        this.tanHalfFov = tanHalfFov;
        this.aspectRatio = aspectRatio;
        float f8 = 14.0F * tanHalfFov * aspectRatio;
        float f9 = 7.8999996F;
        float scale = Math.min(MAX_LETTER_SCALE, f8 * (1.0F - Math.abs(f7)) * 2.0F * 0.6F / f9);
        float x = f + f7 * f8;
        float z = f3 - 14.0F;
        this.wordHalfWidth = f9 * scale * 0.5F;
        float f10 = biome.stageHeight(f, f3);
        float height = MathHelper.clamp(biome.stageHeight(x, z), f10 - 2.0F, f10 + 2.0F);
        this.stage = new MainMenuShaderRenderer.Stage(x, this.wordHalfWidth + STAGE_MARGIN, z, height);
        float f11 = this.surfaceHeight(x, z);

        for (int i = 0; i < 7; i++) {
            Particle particle = this.particles[i];
            particle.scale = scale;
            particle.home.set(x + (i - 3.0F) * LETTER_SPACING * scale, f11 + 0.82F * scale, z);
            if (flag) {
                particle.pos.set(particle.home).add(0.0F, 9.0F + i * 0.6F, 0.0F);
                particle.vel.zero();
                particle.spin.zero();
                particle.rot.identity();
                particle.state = Type.DROP;
                particle.returnTime = -i * 0.08F;
            } else if (particle.state == Type.HOME) {
                particle.pos.set(particle.home);
            }
        }
    }

    public MainMenuShaderRenderer.Stage stage() {
        return this.stage;
    }

    public Vector3f playerSpot() {
        float f = Math.max(Math.min(this.stage.x() + this.wordHalfWidth + 2.2F, this.screenLimitX()), this.clearX() + 0.4F);
        float frontZ = this.frontZ();
        return new Vector3f(f, this.surfaceHeight(f, frontZ), frontZ);
    }

    public float clearX() {
        Particle particle = this.particles[6];
        return particle.home.x + LETTER_HALF_WIDTHS[6] * particle.scale + 0.55F;
    }

    public float frontZ() {
        return this.stage.z() + 0.2F * this.particles[0].scale + 0.55F + 0.3F;
    }

    public float screenLimitX() {
        return this.cameraPosition.x + (this.cameraPosition.z - this.frontZ()) * this.tanHalfFov * this.aspectRatio - 1.6F;
    }

    public boolean settled() {
        for (Particle particle : this.particles) {
            if (particle.state != Type.HOME) {
                return false;
            }
        }

        return true;
    }

    public Vector3f[] perches() {
        Vector3f[] vector3fs = new Vector3f[7];

        for (int i = 0; i < 7; i++) {
            Particle particle = this.particles[i];
            vector3fs[i] = new Vector3f(particle.home).add(PERCH_OFFSETS_X[i] * particle.scale, PERCH_OFFSETS_Y[i] * particle.scale, 0.0F);
        }

        return vector3fs;
    }

    public Vector3f pointAt(float f, float f2, float f3) {
        Vector3f vector3f = this.rayDirection(f, f2);
        return vector3f.mul((f3 - this.cameraPosition.z) / vector3f.z).add(this.cameraPosition);
    }

    public boolean threat(Vector3f vector3f, float f, Vector3f vector3f5, Vector3f vector3f6) {
        float f2 = f;
        boolean flag = false;

        for (Particle particle : this.particles) {
            if (particle.state == Type.FREE || particle.state == Type.HELD) {
                float f3 = particle.pos.distance(vector3f);
                if (f3 < f2) {
                    f2 = f3;
                    vector3f5.set(particle.pos);
                    vector3f6.set(particle.vel);
                    flag = true;
                }
            }
        }

        return flag;
    }

    public void uploadStage(MainMenuShaderRenderer mainMenuShaderRenderer) {
        mainMenuShaderRenderer.set(81, this.stage.x(), this.stage.halfSpan(), this.stage.z(), this.stage.height());
    }

    public boolean anyAway() {
        for (Particle particle : this.particles) {
            if (particle.state == Type.FREE || particle.state == Type.HELD) {
                return true;
            }
        }

        return false;
    }

    public void recallAll() {
        for (Particle particle : this.particles) {
            if (particle.state != Type.HOME && particle.state != Type.DROP) {
                particle.startReturn(1.2F, 9.0F);
            }
        }

        this.heldIndex = -1;
    }

    public boolean press(float f, float f2) {
        Vector3f vector3f = this.rayDirection(f, f2);
        int letter = this.pickLetter(vector3f);
        if (letter < 0) {
            return false;
        } else {
            Particle particle = this.particles[letter];
            float f3 = this.rayHitDistance(particle, vector3f);
            Vector3f vector3f5 = new Vector3f(vector3f).mul(f3).add(this.cameraPosition);
            this.heldIndex = letter;
            this.heldDepth = vector3f5.z;
            this.grabOffset.set(particle.pos).sub(vector3f5);
            particle.state = Type.HELD;
            particle.vel.zero();
            this.callback.grabbed();
            return true;
        }
    }

    public void release() {
        if (this.heldIndex >= 0) {
            Particle particle = this.particles[this.heldIndex];
            this.heldIndex = -1;
            float f = particle.vel.length();
            if (f > 45.0F) {
                particle.vel.mul(45.0F / f);
            }

            particle.state = Type.FREE;
            particle.freeTime = 0.0F;
        }
    }

    public void update(float f, float f2, float f3) {
        if (!(f <= 0.0F)) {
            Vector3f vector3f = this.rayDirection(f2, f3);
            int i = this.heldIndex < 0 ? this.pickLetter(vector3f) : this.heldIndex;
            int i2 = Math.max(1, (int)Math.ceil(f * 240.0F));
            float f4 = f / i2;

            for (int j = 0; j < 7; j++) {
                Particle particle = this.particles[j];
                particle.hover = approach(particle.hover, j == i ? 1.0F : 0.0F, f, 12.0F);
                switch (particle.state) {
                    case HOME:
                        this.updateHome(particle, f, vector3f);
                        break;
                    case DROP:
                        this.updateDrop(particle, f);
                        break;
                    case HELD:
                        this.updateHeld(particle, f, vector3f);
                    case FREE:
                    default:
                        break;
                    case RETURNING:
                        this.updateReturning(particle, f);
                }
            }

            for (int k = 0; k < i2; k++) {
                for (Particle particle2 : this.particles) {
                    if (particle2.state == Type.FREE) {
                        this.updateFree(particle2, f4);
                    }
                }

                this.resolveCollisions();
            }
        }
    }

    private void resolveCollisions() {
        Vector3f vector3f = new Vector3f();

        for (int i = 0; i < 7; i++) {
            Particle particle = this.particles[i];

            for (int j = i + 1; j < 7; j++) {
                Particle particle2 = this.particles[j];
                float inverseMass2 = inverseMass(particle);
                float inverseMass3 = inverseMass(particle2);
                if (!(inverseMass2 + inverseMass3 <= 0.0F) && (particle.state == Type.FREE || particle2.state == Type.FREE)) {
                    float f3 = boxOverlap(particle.pos, particle.rot, halfSize(particle), particle2.pos, particle2.rot, halfSize(particle2), vector3f);
                    if (f3 > 0.0F) {
                        this.separatePair(particle, inverseMass2, particle2, inverseMass3, vector3f, f3);
                    }
                }
            }
        }
    }

    private static float inverseMass(Particle particle) {
        return switch (particle.state) {
            case HOME -> 0.3F;
            case DROP, HELD -> 0.0F;
            case FREE -> 1.0F;
            case RETURNING -> 0.5F;
        };
    }

    private static Vector3f halfSize(Particle particle) {
        return new Vector3f(particle.extents).mul(particle.scale);
    }

    private void separatePair(Particle particle, float f, Particle particle2, float f2, Vector3f vector3f, float f3) {
        float f4 = f + f2;
        particle.pos.fma(-f3 * f / f4, vector3f);
        particle2.pos.fma(f3 * f2 / f4, vector3f);
        Vector3f vector3f5 = new Vector3f(particle2.vel).sub(particle.vel);
        float f5 = vector3f5.dot(vector3f);
        if (!(f5 >= 0.0F)) {
            if (f5 < -3.0F) {
                this.callback.landed(-f5 * 0.6F);
            }

            float f6 = -1.08F * f5 / f4;
            if (particle.state == Type.FREE) {
                particle.vel.fma(-f6 * f, vector3f);
                particle.spin.mul(0.9F);
            }

            if (particle2.state == Type.FREE) {
                particle2.vel.fma(f6 * f2, vector3f);
                particle2.spin.mul(0.9F);
            }
        }
    }

    private static float boxOverlap(
        Vector3f vector3f, Quaternionf quaternionf, Vector3f vector3f5, Vector3f vector3f6, Quaternionf quaternionf2, Vector3f vector3f7, Vector3f vector3f8
    ) {
        Vector3f[] vector3fs = boxAxes(quaternionf);
        Vector3f[] vector3fs2 = boxAxes(quaternionf2);
        Vector3f vector3f9 = new Vector3f(vector3f6).sub(vector3f);
        float maxValue = Float.MAX_VALUE;
        Vector3f vector3f10 = new Vector3f();

        for (int i = 0; i < 15; i++) {
            if (i < 3) {
                vector3f10.set(vector3fs[i]);
            } else if (i < 6) {
                vector3f10.set(vector3fs2[i - 3]);
            } else {
                vector3fs[(i - 6) / 3].cross(vector3fs2[(i - 6) % 3], vector3f10);
                if (vector3f10.lengthSquared() < 1.0E-6F) {
                    continue;
                }

                vector3f10.normalize();
            }

            float f = vector3f9.dot(vector3f10);
            float f2 = projectedRadius(vector3fs, vector3f5, vector3f10) + projectedRadius(vector3fs2, vector3f7, vector3f10);
            float f3 = f2 - Math.abs(f);
            if (f3 <= 0.0F) {
                return 0.0F;
            }

            if (f3 < maxValue) {
                maxValue = f3;
                vector3f8.set(vector3f10).mul(f < 0.0F ? -1.0F : 1.0F);
            }
        }

        return maxValue;
    }

    private static float projectedRadius(Vector3f[] vector3fs, Vector3f vector3f, Vector3f vector3f5) {
        return Math.abs(vector3fs[0].dot(vector3f5)) * vector3f.x + Math.abs(vector3fs[1].dot(vector3f5)) * vector3f.y + Math.abs(vector3fs[2].dot(vector3f5)) * vector3f.z;
    }

    private static Vector3f[] boxAxes(Quaternionf quaternionf) {
        return new Vector3f[]{
            quaternionf.transform(new Vector3f(1.0F, 0.0F, 0.0F)),
            quaternionf.transform(new Vector3f(0.0F, 1.0F, 0.0F)),
            quaternionf.transform(new Vector3f(0.0F, 0.0F, 1.0F))
        };
    }

    public void upload(MainMenuShaderRenderer mainMenuShaderRenderer) {
        for (int i = 0; i < 7; i++) {
            Particle particle = this.particles[i];
            mainMenuShaderRenderer.set(7 + i, particle.pos.x, particle.pos.y, particle.pos.z, particle.scale);
            particle.rot.get(this.rotationMatrix);

            for (int j = 0; j < 3; j++) {
                this.rotationMatrix.getColumn(j, this.rotationColumn);
                mainMenuShaderRenderer.set(15 + i * 3 + j, this.rotationColumn.x, this.rotationColumn.y, this.rotationColumn.z, j == 0 ? particle.hover : 0.0F);
            }
        }
    }

    private float surfaceHeight(float f, float f2) {
        return this.biome.surface(f, f2, this.stage);
    }

    private float groundHeight(float f, float f2) {
        return this.biome.ground(f, f2, this.stage);
    }

    private float groundPenetration(Particle particle) {
        float f = 0.0F;
        Vector3f vector3f = new Vector3f();

        for (int i = 0; i < 8; i++) {
            cornerOffset(particle, i, vector3f);
            f = Math.max(f, this.groundHeight(particle.pos.x + vector3f.x, particle.pos.z + vector3f.z) - (particle.pos.y + vector3f.y));
        }

        return f;
    }

    private static void cornerOffset(Particle particle, int i, Vector3f vector3f) {
        vector3f.set(
                (i & 1) == 0 ? -particle.extents.x : particle.extents.x,
                (i & 2) == 0 ? -particle.extents.y : particle.extents.y,
                (i & 4) == 0 ? -particle.extents.z : particle.extents.z
            )
            .mul(particle.scale);
        particle.rot.transform(vector3f);
    }

    private void updateHome(Particle particle, float f, Vector3f vector3f) {
        particle.pos.lerp(particle.home, 1.0F - (float)Math.exp(-12.0F * f));
        float f2 = (particle.home.z - this.cameraPosition.z) / vector3f.z;
        float f3 = this.cameraPosition.x + vector3f.x * f2;
        float f4 = MathHelper.clamp((f3 - particle.home.x) * 0.035F, -0.3F, 0.3F);
        Quaternionf quaternionf = new Quaternionf().rotationY(f4);
        particle.rot.slerp(quaternionf, 1.0F - (float)Math.exp(-5.0F * f)).normalize();
        particle.spin.zero();
        particle.vel.zero();
    }

    private void updateDrop(Particle particle, float f) {
        particle.returnTime += f;
        if (!(particle.returnTime < 0.0F)) {
            particle.vel.y -= 20.0F * f;
            particle.pos.y += particle.vel.y * f;
            if (!(particle.pos.y > particle.home.y)) {
                particle.pos.y = particle.home.y;
                if (particle.vel.y < -2.0F) {
                    this.callback.landed(-particle.vel.y);
                    particle.vel.y = -particle.vel.y * 0.35F;
                } else {
                    particle.vel.zero();
                    particle.state = Type.HOME;
                }
            }
        }
    }

    private void updateHeld(Particle particle, float f, Vector3f vector3f) {
        float f2 = (this.heldDepth - this.cameraPosition.z) / vector3f.z;
        Vector3f vector3f5 = new Vector3f(vector3f).mul(f2).add(this.cameraPosition).add(this.grabOffset);
        float boundingRadius2 = boundingRadius(particle);
        float f4 = this.halfViewWidth(vector3f5.z) - boundingRadius2;
        vector3f5.x = MathHelper.clamp(vector3f5.x, this.cameraPosition.x - f4, this.cameraPosition.x + f4);
        vector3f5.y = Math.min(vector3f5.y, this.viewTop(vector3f5.z) - boundingRadius2);
        vector3f5.y = Math.max(vector3f5.y, this.surfaceHeight(vector3f5.x, vector3f5.z) + 0.82F * particle.scale);
        Vector3f vector3f6 = new Vector3f(particle.pos);
        particle.pos.lerp(vector3f5, 1.0F - (float)Math.exp(-24.0F * f));
        Vector3f vector3f7 = new Vector3f(particle.pos).sub(vector3f6).div(f);
        particle.vel.lerp(vector3f7, 1.0F - (float)Math.exp(-18.0F * f));
        Vector3f vector3f8 = new Vector3f(0.0F, 0.0F, -particle.vel.x * 0.22F);
        particle.spin.lerp(vector3f8, 1.0F - (float)Math.exp(-8.0F * f));
        integrateSpin(particle, f);
        particle.rot.slerp(new Quaternionf(), 1.0F - (float)Math.exp(-2.5F * f)).normalize();
    }

    private void updateFree(Particle particle, float f) {
        particle.freeTime += f;
        boolean inWater = particle.pos.y < this.biome.waterTop() && this.groundHeight(particle.pos.x, particle.pos.z) < this.biome.waterTop();
        if (inWater && !particle.inWater) {
            this.callback.splashed(particle.vel.length());
            particle.vel.mul(0.45F);
            particle.spin.mul(0.45F);
        }

        particle.inWater = inWater;
        if (inWater) {
            particle.vel.y -= 1.5999999F * f;
            particle.vel.mul((float)Math.exp(-2.5F * f));
            particle.spin.mul((float)Math.exp(-1.8F * f));
            float f2 = particle.freeTime + particle.home.x;
            particle.spin.add(MathHelper.sin(f2 * 1.3F) * 0.4F * f, 0.0F, MathHelper.cos(f2 * 1.1F) * 0.4F * f);
        } else {
            particle.vel.y -= 20.0F * f;
            particle.vel.mul(1.0F - 0.08F * f);
            particle.spin.mul(1.0F - 0.25F * f);
        }

        particle.pos.fma(f, particle.vel);
        integrateSpin(particle, f);
        this.keepOnPlane(particle, f);
        this.collideWithGround(particle, f);
        this.keepOnScreen(particle);
        if (particle.freeTime >= FREE_TIMEOUT_SECONDS) {
            particle.startReturn(3.0F, 6.0F);
        }
    }

    private void updateReturning(Particle particle, float f) {
        particle.returnTime += f;
        float f2 = smoothstep(Math.min(1.0F, particle.returnTime / particle.returnRamp));
        float f3 = 2.0F * (float)Math.sqrt(particle.stiffness) * Math.max(f2, 0.35F);
        float f4 = Math.min(2.5F, Math.abs(particle.home.x - particle.pos.x) + Math.abs(particle.home.z - particle.pos.z)) * 0.3F;
        Vector3f vector3f = new Vector3f(particle.home).add(0.0F, f4, 0.0F);
        Vector3f vector3f5 = vector3f.sub(particle.pos).mul(particle.stiffness * f2).fma(-f3, particle.vel);
        particle.vel.fma(f, vector3f5);
        particle.pos.fma(f, particle.vel);
        float groundPenetration = this.groundPenetration(particle);
        if (groundPenetration > 0.0F) {
            particle.pos.y += groundPenetration;
            particle.vel.y = Math.max(particle.vel.y, 0.0F);
        }

        particle.spin.mul((float)Math.exp(-3.0F * f));
        integrateSpin(particle, f);
        particle.rot.slerp(new Quaternionf(), (1.0F - (float)Math.exp(-3.5F * f)) * f2).normalize();
        boolean flag = particle.pos.distance(particle.home) < 0.02F && particle.vel.length() < 0.15F && Math.abs(particle.rot.w) > 0.9995F;
        if (flag) {
            particle.state = Type.HOME;
            this.callback.returned();
        }
    }

    private void collideWithGround(Particle particle, float f) {
        float f2 = 0.0F;
        Vector3f vector3f = new Vector3f();
        boolean flag = particle.airTime >= 0.08F;

        for (int i = 0; i < 8; i++) {
            cornerOffset(particle, i, vector3f);
            float f3 = this.groundHeight(particle.pos.x + vector3f.x, particle.pos.z + vector3f.z) - (particle.pos.y + vector3f.y);
            if (f3 > 0.0F) {
                f2 = Math.max(f2, f3);
                if (this.bounceCorner(particle, vector3f, flag)) {
                    flag = false;
                }
            }
        }

        particle.airTime = f2 > 0.0F ? 0.0F : particle.airTime + f;
        if (f2 > 0.0F) {
            particle.pos.y += f2;
            if (particle.vel.lengthSquared() < 0.05F && particle.spin.lengthSquared() < 0.05F) {
                particle.vel.mul(1.0F - Math.min(1.0F, 6.0F * f));
                particle.spin.mul(1.0F - Math.min(1.0F, 6.0F * f));
            }
        }
    }

    private boolean bounceCorner(Particle particle, Vector3f vector3f, boolean flag) {
        Vector3f vector3f5 = new Vector3f(particle.spin).cross(vector3f).add(particle.vel);
        float y = vector3f5.y;
        if (y >= 0.0F) {
            return false;
        } else {
            boolean flag2 = flag && y < -2.5F;
            if (flag2) {
                this.callback.landed(-y);
            }

            Vector3f vector3f6 = new Vector3f(0.0F, 1.0F, 0.0F);
            float f = -1.35F * y / this.impulseDenominator(particle, vector3f, vector3f6);
            this.applyImpulse(particle, vector3f, vector3f6.mul(f));
            Vector3f vector3f7 = new Vector3f(particle.spin).cross(vector3f).add(particle.vel);
            vector3f7.y = 0.0F;
            float f2 = vector3f7.length();
            if (f2 > 1.0E-4F) {
                Vector3f vector3f8 = vector3f7.div(f2);
                float f3 = MathHelper.clamp(f2 / this.impulseDenominator(particle, vector3f, vector3f8), 0.0F, 0.6F * f);
                this.applyImpulse(particle, vector3f, vector3f8.mul(-f3));
            }

            return flag2;
        }
    }

    private void applyImpulse(Particle particle, Vector3f vector3f, Vector3f vector3f5) {
        particle.vel.add(vector3f5);
        particle.spin.add(this.applyInverseInertia(particle, new Vector3f(vector3f).cross(vector3f5)));
    }

    private float impulseDenominator(Particle particle, Vector3f vector3f, Vector3f vector3f5) {
        Vector3f vector3f6 = this.applyInverseInertia(particle, new Vector3f(vector3f).cross(vector3f5)).cross(vector3f);
        return 1.0F + vector3f5.dot(vector3f6);
    }

    private Vector3f applyInverseInertia(Particle particle, Vector3f vector3f) {
        Vector3f vector3f5 = new Quaternionf(particle.rot).conjugate().transform(new Vector3f(vector3f));
        float f = particle.scale * particle.scale;
        float f2 = particle.extents.x * 2.0F;
        float f3 = particle.extents.y * 2.0F;
        float f4 = particle.extents.z * 2.0F;
        vector3f5.x /= (f3 * f3 + f4 * f4) * f / 12.0F;
        vector3f5.y /= (f2 * f2 + f4 * f4) * f / 12.0F;
        vector3f5.z /= (f2 * f2 + f3 * f3) * f / 12.0F;
        return particle.rot.transform(vector3f5);
    }

    private void keepOnPlane(Particle particle, float f) {
        float delta = 1.0F - (float)Math.exp(-10.0F * f);
        particle.vel.z *= 1.0F - delta;
        particle.pos.z = MathHelper.clamp(MathHelper.lerp(delta, particle.pos.z, particle.home.z), particle.home.z - 0.3F, particle.home.z + 0.3F);
        float f2 = (float)Math.exp(-12.0F * f);
        particle.spin.x *= f2;
        particle.spin.y *= f2;
        float f3 = (float)Math.sqrt(particle.rot.z * particle.rot.z + particle.rot.w * particle.rot.w);
        Quaternionf quaternionf = f3 > 1.0E-4F ? new Quaternionf(0.0F, 0.0F, particle.rot.z / f3, particle.rot.w / f3) : new Quaternionf();
        particle.rot.slerp(quaternionf, 1.0F - f2).normalize();
    }

    private void keepOnScreen(Particle particle) {
        float boundingRadius2 = boundingRadius(particle);
        float f2 = this.halfViewWidth(particle.pos.z) - boundingRadius2;
        if (particle.pos.x > this.cameraPosition.x + f2) {
            particle.pos.x = this.cameraPosition.x + f2;
            particle.vel.x = -Math.abs(particle.vel.x) * 0.5F;
            particle.spin.z *= -0.5F;
        } else if (particle.pos.x < this.cameraPosition.x - f2) {
            particle.pos.x = this.cameraPosition.x - f2;
            particle.vel.x = Math.abs(particle.vel.x) * 0.5F;
            particle.spin.z *= -0.5F;
        }

        float y = this.viewTop(particle.pos.z) - boundingRadius2;
        if (particle.pos.y > y) {
            particle.pos.y = y;
            particle.vel.y = Math.min(particle.vel.y, 0.0F);
        }
    }

    private static float boundingRadius(Particle particle) {
        return Math.max(particle.extents.x, particle.extents.y) * particle.scale + 0.15F;
    }

    private float halfViewWidth(float f) {
        return (this.cameraPosition.z - f) * this.tanHalfFov * this.aspectRatio;
    }

    private float viewTop(float f) {
        return this.cameraPosition.y + (this.cameraPosition.z - f) * (float)Math.tan(Math.atan(this.tanHalfFov) + this.cameraPitch);
    }

    public float screenLeft(float f) {
        return this.cameraPosition.x - this.halfViewWidth(f);
    }

    public float screenRight(float f) {
        return this.cameraPosition.x + this.halfViewWidth(f);
    }

    public float screenTop(float f) {
        return this.viewTop(f);
    }

    public float surfaceAt(float f, float f2) {
        return this.surfaceHeight(f, f2);
    }

    private static void integrateSpin(Particle particle, float f) {
        float f2 = particle.spin.length();
        if (!(f2 < 1.0E-5F)) {
            Quaternionf quaternionf = new Quaternionf().rotationAxis(f2 * f, particle.spin.x / f2, particle.spin.y / f2, particle.spin.z / f2);
            particle.rot.premul(quaternionf).normalize();
        }
    }

    private int pickLetter(Vector3f vector3f) {
        int i = -1;
        float maxValue = Float.MAX_VALUE;

        for (int j = 0; j < 7; j++) {
            float f = this.rayHitDistance(this.particles[j], vector3f);
            if (f > 0.0F && f < maxValue) {
                maxValue = f;
                i = j;
            }
        }

        return i;
    }

    private float rayHitDistance(Particle particle, Vector3f vector3f) {
        Quaternionf conjugate = new Quaternionf(particle.rot).conjugate();
        Vector3f vector3f5 = conjugate.transform(new Vector3f(this.cameraPosition).sub(particle.pos));
        Vector3f vector3f6 = conjugate.transform(new Vector3f(vector3f));
        float f = -Float.MAX_VALUE;
        float maxValue = Float.MAX_VALUE;

        for (int i = 0; i < 3; i++) {
            float f2 = vector3f5.get(i);
            float f3 = vector3f6.get(i);
            float f4 = particle.extents.get(i) * particle.scale * (i == 2 ? 1.6F : 1.0F);
            if (Math.abs(f3) < 1.0E-6F) {
                if (Math.abs(f2) > f4) {
                    return -1.0F;
                }
            } else {
                float f5 = (-f4 - f2) / f3;
                float f6 = (f4 - f2) / f3;
                f = Math.max(f, Math.min(f5, f6));
                maxValue = Math.min(maxValue, Math.max(f5, f6));
            }
        }

        return f <= maxValue && maxValue > 0.0F ? Math.max(f, 0.0F) : -1.0F;
    }

    private Vector3f rayDirection(float f, float f2) {
        Vector3f vector3f = new Vector3f(f * this.tanHalfFov * this.aspectRatio, f2 * this.tanHalfFov, -1.0F).normalize();
        float f3 = MathHelper.cos(this.cameraPitch);
        float f4 = MathHelper.sin(this.cameraPitch);
        return vector3f.set(vector3f.x, vector3f.y * f3 - vector3f.z * f4, vector3f.y * f4 + vector3f.z * f3);
    }

    private static float approach(float f, float f2, float f3, float f4) {
        return f + (f2 - f) * (1.0F - (float)Math.exp(-f4 * f3));
    }

    private static float smoothstep(float f) {
        return f * f * (3.0F - 2.0F * f);
    }

    @Environment(EnvType.CLIENT)
    public interface Callback {
        void grabbed();

        void landed(float f);

        void returned();

        void splashed(float f);
    }

    @Environment(EnvType.CLIENT)
    private static final class Particle {
        final Vector3f home = new Vector3f();
        final Vector3f pos = new Vector3f();
        final Vector3f vel = new Vector3f();
        final Vector3f spin = new Vector3f();
        final Quaternionf rot = new Quaternionf();
        final Vector3f extents;
        Type state = Type.HOME;
        float scale = 1.0F;
        float hover;
        float freeTime;
        boolean inWater;
        float airTime = 0.08F;
        float returnTime;
        float returnRamp;
        float stiffness;

        Particle(Vector3f extents) {
            this.extents = extents;
        }

        void startReturn(float returnRamp, float stiffness) {
            this.state = Type.RETURNING;
            this.returnTime = 0.0F;
            this.returnRamp = returnRamp;
            this.stiffness = stiffness;
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        HOME,
        DROP,
        HELD,
        FREE,
        RETURNING;
    }
}
