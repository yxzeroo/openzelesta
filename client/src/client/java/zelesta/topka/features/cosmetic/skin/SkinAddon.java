package zelesta.topka.features.cosmetic.skin;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;
import zelesta.topka.features.cosmetic.Cosmetic;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.CosmeticSlot;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoModel;
import zelesta.topka.features.cosmetic.model.GeoParser;

@Environment(EnvType.CLIENT)
public final class SkinAddon implements Cosmetic {
    private static final String[] PART_NAMES = new String[]{"Head", "Body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"};
    private static final String[] LOWERCASE_HEAD_PART_NAMES = new String[]{"head", "Body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"};
    public static final List<SkinAddon> ALL = List.of(
        new SkinAddon("akita_neru", "Akita Neru", PART_NAMES),
        new SkinAddon("android", "Android", PART_NAMES),
        new SkinAddon("aria", "Aria", LOWERCASE_HEAD_PART_NAMES),
        new SkinAddon("baron", "Baron Bunny", PART_NAMES),
        new SkinAddon("beardie", "Beardie", new String[]{"Head", "Body", "Left Arm", "Right Arm", "Left Leg", "Right Leg"}),
        new SkinAddon("cotton", "Cotton", LOWERCASE_HEAD_PART_NAMES),
        new SkinAddon("elise", "Elise", new String[]{"head", "body", "l_arm", "r_arm", "l_leg", "r_leg"}),
        new SkinAddon("goldenglow", "Goldenglow", new String[]{"FHead", "Body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"}),
        new SkinAddon("kaltsit", "Kal'tsit", PART_NAMES),
        new SkinAddon("mikie", "Mikie", LOWERCASE_HEAD_PART_NAMES),
        new SkinAddon("miku", "Miku", PART_NAMES),
        new SkinAddon("mothi", "Mothi", new String[]{"head", "Body", "LeftArm", "RightArm", "Leftleg", "Rightleg"}),
        new SkinAddon("mothli", "Mothli", new String[]{"head", "body", "LeftArm", "RightArm", "LeftLeg", "RightLeg"}),
        new SkinAddon("peter", "Peter", PART_NAMES),
        new SkinAddon("repo", "Repo", new String[]{"head", "body", "leftarm", "rightarm", "leftleg", "rightleg"}),
        new SkinAddon("turbo_granny", "Turbo Granny", PART_NAMES),
        new SkinAddon("goose", "Untitled Goose", new String[]{"head", "gorso", "leftwing", "rightwing", "chknlegleft", "chknlegright"}),
        new SkinAddon("wheelchair", "Wheelchair", PART_NAMES)
    );
    private final String key;
    private final String displayName;
    private final String[] boneNames;
    public final Identifier texture;
    private GeoModel geoModel;
    private GeoBone headBone;
    private HeadFit headFit;
    private SkinClips clips;
    private SkinPhysics skinPhysics;
    private boolean loadFailed;

    private SkinAddon(String key2, String displayName, String[] textArray) {
        this.key = key2;
        this.displayName = displayName;
        this.boneNames = textArray;
        this.texture = CosmeticResources.id("textures/cosmetic/skins/" + key2 + ".png");
    }

    public GeoModel model() {
        if (this.geoModel == null && !this.loadFailed) {
            try {
                this.geoModel = GeoParser.parse(CosmeticResources.read("cosmetic/skins/" + this.key + ".geo.json"));
                String text = "cosmetic/skins/" + this.key + ".anim.json";
                this.clips = CosmeticResources.exists(text) ? SkinClips.parse(CosmeticResources.read(text)) : null;
                this.skinPhysics = SkinPhysics.applies(this.geoModel) ? new SkinPhysics() : null;
                this.headBone = this.geoModel.bone(this.boneNames[0]);
                this.headFit = this.headBone == null ? null : HeadFit.of(this.headBone);
            } catch (RuntimeException exception) {
                this.loadFailed = true;
                CosmeticResources.LOGGER.warn("Failed to load skin {}", this.key, exception);
            }
        }

        return this.geoModel;
    }

    public SkinClips clips() {
        return this.clips;
    }

    public GeoBone headBone() {
        return this.headBone;
    }

    public HeadFit headFit() {
        return this.headFit;
    }

    public void pose(GeoModel geoModel, float[][] floats, SkinAnimator skinAnimator, AbstractClientPlayerEntity player) {
        geoModel.resetToBasePose();
        if (floats != null) {
            for (int i = 0; i < this.boneNames.length; i++) {
                GeoBone geoBone = geoModel.bone(this.boneNames[i]);
                if (geoBone != null) {
                    float[] basePose = geoModel.basePose(geoBone);
                    geoBone.rotX = basePose[0] - floats[i][0];
                    geoBone.rotY = basePose[1] - floats[i][1];
                    geoBone.rotZ = basePose[2] + floats[i][2];
                }
            }
        }

        if (this.clips != null) {
            skinAnimator.apply(geoModel, this.clips, player);
        }

        if (this.skinPhysics != null && player != null) {
            this.skinPhysics.apply(geoModel, player);
        }
    }

    public static float[][] captureLimbs(PlayerEntityModel playerEntityModel) {
        return new float[][]{
            rotationOf(playerEntityModel.head),
            rotationOf(playerEntityModel.body),
            rotationOf(playerEntityModel.leftArm),
            rotationOf(playerEntityModel.rightArm),
            rotationOf(playerEntityModel.leftLeg),
            rotationOf(playerEntityModel.rightLeg)
        };
    }

    private static float[] rotationOf(ModelPart modelPart) {
        return new float[]{modelPart.pitch, modelPart.yaw, modelPart.roll};
    }

    @Override
    public String key() {
        return this.key;
    }

    @Override
    public String displayName() {
        return this.displayName;
    }

    @Override
    public CosmeticSlot slot() {
        return CosmeticSlot.SKINS;
    }
}
