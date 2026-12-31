package zelesta.hud.render.style;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class GlassStyle {
    public float blur = 0.8F;
    public float refraction = 7.0F;
    public float bevel = 10.0F;
    public float curve = 2.0F;
    public float magnify = 1.0F;
    public float dispersion = 0.2F;
    public float specular = 0.4F;
    public float sharpness = 5.0F;
    public int specularColor = -1;
    public float rim = 0.25F;
    public float rimWidth = 1.5F;
    public float fresnel = 0.0F;
    public float saturation = 1.25F;
    public float brightness = 0.0F;
    public float contrast = 1.0F;
    public float grain = 0.0F;
    public float wobble = 0.0F;
    public float wobbleScale = 1.0F;
    public float wobbleSpeed = 1.0F;
    public float depth = 0.08F;
    public Paint tint = Paint.solid(-2146562542);
    public int getName = -1;
    public boolean lightFollowsMouse = false;

    public static GlassStyle clear() {
        GlassStyle glassStyle = new GlassStyle();
        glassStyle.blur = 0.05F;
        glassStyle.refraction = 9.0F;
        glassStyle.dispersion = 0.35F;
        glassStyle.specular = 0.6F;
        glassStyle.rim = 0.4F;
        glassStyle.saturation = 1.4F;
        glassStyle.depth = 0.05F;
        glassStyle.tint = Paint.solid(520093696);
        return glassStyle;
    }

    public static GlassStyle light() {
        GlassStyle glassStyle = new GlassStyle();
        glassStyle.blur = 0.85F;
        glassStyle.refraction = 6.0F;
        glassStyle.specular = 0.45F;
        glassStyle.rim = 0.35F;
        glassStyle.tint = Paint.solid(1945301751);
        glassStyle.getName = -14935010;
        return glassStyle;
    }

    public static GlassStyle dark() {
        GlassStyle glassStyle = new GlassStyle();
        glassStyle.blur = 0.8F;
        glassStyle.refraction = 6.0F;
        glassStyle.specular = 0.35F;
        glassStyle.rim = 0.22F;
        glassStyle.tint = Paint.solid(-2146562542);
        return glassStyle;
    }

    public static GlassStyle lens() {
        GlassStyle glassStyle = new GlassStyle();
        glassStyle.blur = 0.0F;
        glassStyle.refraction = 5.0F;
        glassStyle.bevel = 8.0F;
        glassStyle.dispersion = 0.28F;
        glassStyle.specular = 0.9F;
        glassStyle.rim = 0.55F;
        glassStyle.saturation = 1.15F;
        glassStyle.tint = Paint.solid(184549375);
        return glassStyle;
    }

    public GlassStyle copy() {
        GlassStyle glassStyle = new GlassStyle();
        glassStyle.blur = this.blur;
        glassStyle.refraction = this.refraction;
        glassStyle.bevel = this.bevel;
        glassStyle.curve = this.curve;
        glassStyle.magnify = this.magnify;
        glassStyle.dispersion = this.dispersion;
        glassStyle.specular = this.specular;
        glassStyle.sharpness = this.sharpness;
        glassStyle.specularColor = this.specularColor;
        glassStyle.rim = this.rim;
        glassStyle.rimWidth = this.rimWidth;
        glassStyle.fresnel = this.fresnel;
        glassStyle.saturation = this.saturation;
        glassStyle.brightness = this.brightness;
        glassStyle.contrast = this.contrast;
        glassStyle.grain = this.grain;
        glassStyle.wobble = this.wobble;
        glassStyle.wobbleScale = this.wobbleScale;
        glassStyle.wobbleSpeed = this.wobbleSpeed;
        glassStyle.depth = this.depth;
        glassStyle.tint = this.tint;
        glassStyle.getName = this.getName;
        glassStyle.lightFollowsMouse = this.lightFollowsMouse;
        return glassStyle;
    }

    public float labelBrightness() {
        return (
                ArgbUtil.getRed(this.getName) * 0.2126F
                    + ArgbUtil.getGreen(this.getName) * 0.7152F
                    + ArgbUtil.getBlue(this.getName) * 0.0722F
            )
            / 255.0F;
    }

    public static GlassStyle lerp(GlassStyle glassStyle, GlassStyle glassStyle2, float f) {
        GlassStyle glassStyle3 = (f < 0.5F ? glassStyle : glassStyle2).copy();
        glassStyle3.blur = lerpFloat(glassStyle.blur, glassStyle2.blur, f);
        glassStyle3.refraction = lerpFloat(glassStyle.refraction, glassStyle2.refraction, f);
        glassStyle3.bevel = lerpFloat(glassStyle.bevel, glassStyle2.bevel, f);
        glassStyle3.curve = lerpFloat(glassStyle.curve, glassStyle2.curve, f);
        glassStyle3.magnify = lerpFloat(glassStyle.magnify, glassStyle2.magnify, f);
        glassStyle3.dispersion = lerpFloat(glassStyle.dispersion, glassStyle2.dispersion, f);
        glassStyle3.specular = lerpFloat(glassStyle.specular, glassStyle2.specular, f);
        glassStyle3.sharpness = lerpFloat(glassStyle.sharpness, glassStyle2.sharpness, f);
        glassStyle3.specularColor = ArgbUtil.lerp(glassStyle.specularColor, glassStyle2.specularColor, f);
        glassStyle3.rim = lerpFloat(glassStyle.rim, glassStyle2.rim, f);
        glassStyle3.rimWidth = lerpFloat(glassStyle.rimWidth, glassStyle2.rimWidth, f);
        glassStyle3.fresnel = lerpFloat(glassStyle.fresnel, glassStyle2.fresnel, f);
        glassStyle3.saturation = lerpFloat(glassStyle.saturation, glassStyle2.saturation, f);
        glassStyle3.brightness = lerpFloat(glassStyle.brightness, glassStyle2.brightness, f);
        glassStyle3.contrast = lerpFloat(glassStyle.contrast, glassStyle2.contrast, f);
        glassStyle3.grain = lerpFloat(glassStyle.grain, glassStyle2.grain, f);
        glassStyle3.wobble = lerpFloat(glassStyle.wobble, glassStyle2.wobble, f);
        glassStyle3.wobbleScale = lerpFloat(glassStyle.wobbleScale, glassStyle2.wobbleScale, f);
        glassStyle3.wobbleSpeed = lerpFloat(glassStyle.wobbleSpeed, glassStyle2.wobbleSpeed, f);
        glassStyle3.depth = lerpFloat(glassStyle.depth, glassStyle2.depth, f);
        glassStyle3.getName = ArgbUtil.lerp(glassStyle.getName, glassStyle2.getName, f);
        if (glassStyle.tint.type() == Paint.Type.SOLID && glassStyle2.tint.type() == Paint.Type.SOLID) {
            glassStyle3.tint = Paint.solid(ArgbUtil.lerp(glassStyle.tint.getColor(0), glassStyle2.tint.getColor(0), f));
        }

        return glassStyle3;
    }

    private static float lerpFloat(float f, float f2, float f3) {
        return f + (f2 - f) * f3;
    }
}
