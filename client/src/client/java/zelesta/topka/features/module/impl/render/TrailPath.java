package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
final class TrailPath {
    private static final double MIN_NODE_SPACING = 0.14;
    private static final double TELEPORT_DISTANCE = 6.0;
    private static final int MAX_NODES = 512;
    private static final int SMOOTHING_PASSES = 3;
    private static final int SUBDIVISIONS = 4;
    private static final double FADE_IN_START = 0.16;
    private static final double FADE_IN_END = 0.9;
    private final List<Node> nodes = new ArrayList<>();
    int count;
    float presence;
    float[] x = new float[0];
    float[] y = new float[0];
    float[] z = new float[0];
    float[] sideX = new float[0];
    float[] sideZ = new float[0];
    float[] height = new float[0];
    float[] life = new float[0];
    double[] born = new double[0];
    double[] travelled = new double[0];
    private double trimmedDistance;

    void clear() {
        this.nodes.clear();
        this.count = 0;
        this.trimmedDistance = 0.0;
    }

    boolean update(Node particle, Vec3d vec, double d) {
        if (!this.nodes.isEmpty() && this.nodes.getLast().distance(particle) > TELEPORT_DISTANCE) {
            this.clear();
        }

        if (this.nodes.isEmpty() || this.nodes.getLast().distance(particle) >= MIN_NODE_SPACING) {
            this.nodes.add(particle);
        }

        while (this.nodes.size() > 1 && (this.nodes.size() > MAX_NODES || particle.born() - this.nodes.get(1).born() > d)) {
            this.trimmedDistance = this.trimmedDistance + this.nodes.get(0).distance(this.nodes.get(1));
            this.nodes.removeFirst();
        }

        Node[] particles = this.smoothedNodes(particle);
        this.count = 0;
        if (particles.length < 2) {
            return false;
        } else {
            this.ensureCapacity((particles.length - 1) * 4 + 1);

            for (int i = 0; i < particles.length - 1; i++) {
                Node particle2 = particles[Math.max(0, i - 1)];
                Node particle3 = particles[i];
                Node particle4 = particles[i + 1];
                Node particle5 = particles[Math.min(particles.length - 1, i + 2)];

                for (int j = i == 0 ? 0 : 1; j <= 4; j++) {
                    double delta = j / 4.0;
                    Node particle6 = particle3.mix(particle4, delta);
                    this.addSample(
                        particle6,
                        catmullRom(particle2.x, particle3.x, particle4.x, particle5.x, delta) - vec.x,
                        catmullRom(particle2.y, particle3.y, particle4.y, particle5.y, delta) - vec.y,
                        catmullRom(particle2.z, particle3.z, particle4.z, particle5.z, delta) - vec.z,
                        particle.born(),
                        d
                    );
                }
            }

            double d3 = this.travelled[this.count - 1] - this.trimmedDistance;
            this.presence = LightMesh.smoothstep((float)((d3 - FADE_IN_START) / 0.74));
            return this.presence > 0.0F;
        }
    }

    private Node[] smoothedNodes(Node particle) {
        Node[] particles = new Node[this.nodes.size() + 1];

        for (int i = 0; i < this.nodes.size(); i++) {
            particles[i] = this.nodes.get(i);
        }

        particles[particles.length - 1] = particle;

        for (int j = 0; j < SMOOTHING_PASSES; j++) {
            Node particle2 = particles[0];

            for (int k = 1; k < particles.length - 1; k++) {
                Node particle3 = particles[k];
                Node particle4 = particle2.mix(particles[k + 1], 0.5).mix(particle3, 0.5);
                particles[k] = new Node(particle4.x, particle4.y, particle4.z, particle4.sideX, particle4.sideZ, particle4.height, particle3.born);
                particle2 = particle3;
            }
        }

        return particles;
    }

    private void addSample(Node particle, double d, double d2, double d3, double d4, double d5) {
        int i = this.count++;
        this.x[i] = (float)d;
        this.y[i] = (float)d2;
        this.z[i] = (float)d3;
        float f = (float)Math.max(1.0E-4, Math.hypot(particle.sideX, particle.sideZ));
        this.sideX[i] = (float)particle.sideX / f;
        this.sideZ[i] = (float)particle.sideZ / f;
        this.height[i] = (float)particle.height;
        this.life[i] = MathHelper.clamp((float)(1.0 - (d4 - particle.born) / d5), 0.0F, 1.0F);
        this.born[i] = particle.born;
        this.travelled[i] = i == 0
            ? this.trimmedDistance
            : this.travelled[i - 1]
                + Math.sqrt(
                    MathHelper.square(this.x[i] - this.x[i - 1])
                        + MathHelper.square(this.y[i] - this.y[i - 1])
                        + MathHelper.square(this.z[i] - this.z[i - 1])
                );
    }

    private void ensureCapacity(int i) {
        if (this.x.length < i) {
            int i2 = i + 128;
            this.x = new float[i2];
            this.y = new float[i2];
            this.z = new float[i2];
            this.sideX = new float[i2];
            this.sideZ = new float[i2];
            this.height = new float[i2];
            this.life = new float[i2];
            this.born = new double[i2];
            this.travelled = new double[i2];
        }
    }

    private static double catmullRom(double d, double d2, double d3, double d4, double d5) {
        double d6 = d5 * d5;
        return 0.5
            * (
                2.0 * d2
                    + (d3 - d) * d5
                    + (2.0 * d - 5.0 * d2 + 4.0 * d3 - d4) * d6
                    + (3.0 * d2 - d - 3.0 * d3 + d4) * d6 * d5
            );
    }

    @Environment(EnvType.CLIENT)
    record Node(double x, double y, double z, double sideX, double sideZ, double height, double born) {
        Node mix(Node particle, double delta) {
            return new Node(
                MathHelper.lerp(delta, this.x, particle.x),
                MathHelper.lerp(delta, this.y, particle.y),
                MathHelper.lerp(delta, this.z, particle.z),
                MathHelper.lerp(delta, this.sideX, particle.sideX),
                MathHelper.lerp(delta, this.sideZ, particle.sideZ),
                MathHelper.lerp(delta, this.height, particle.height),
                MathHelper.lerp(delta, this.born, particle.born)
            );
        }

        double distance(Node particle) {
            return Math.sqrt(MathHelper.square(this.x - particle.x) + MathHelper.square(this.y - particle.y) + MathHelper.square(this.z - particle.z));
        }
    }
}
