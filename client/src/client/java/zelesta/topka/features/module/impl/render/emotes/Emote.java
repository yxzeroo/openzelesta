package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public enum Emote {
    WITCH_FLIGHT("Witch Flight", 5.0F, EmoteProp.BROOM) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.witchFlight(emotePose, f2);
        }
    },
    HOBBY_HORSE("Hobby Horse", 4.8F, EmoteProp.HOBBY_HORSE) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.hobbyHorse(emotePose, f2);
        }
    },
    BEAR_RODEO("Bear Rodeo", 6.4F, EmoteProp.BEAR) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.bearRide(emotePose, f2);
        }
    },
    TNT_ROCKET("TNT Rocket", 6.0F, EmoteProp.TNT) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.tntRocket(emotePose, f2);
        }
    },
    MAGIC_CARPET("Magic Carpet", 7.0F, EmoteProp.CARPET) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.magicCarpet(emotePose, f2);
        }
    },
    GUITAR_SOLO("Guitar Solo", 4.4F, EmoteProp.GUITAR) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.guitarSolo(emotePose, f2);
        }
    },
    PIG_RACER("Pig Racer", 5.0F, EmoteProp.PIG) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.pigRacer(emotePose, f2);
        }
    },
    MONEY_SPREAD("Money Spread", 4.0F, EmoteProp.CASH) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.moneySpread(emotePose, f2);
        }
    },
    AK_SPRAY("AK Spray", 3.2F, EmoteProp.AK47) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.akSpray(emotePose, f2);
        }
    },
    MAYBACH_BOUNCE("Maybach Bounce", 4.8F, EmoteProp.MAYBACH) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            EmotesAnimator.maybachBounce(emotePose, f2);
        }
    },
    HELLO("Hello", 3.4F) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            float f3 = Emote.smoothstep(f2 * 2.2F);
            float f4 = MathHelper.sin(f2 * 2.2F);
            float f5 = MathHelper.sin(f2 * 9.0F) * f3;
            emotePose.rightArmPitch = -2.9F * f3;
            emotePose.rightArmRoll = (0.5F + f5 * 0.38F) * f3;
            emotePose.rightArmYaw = -0.12F * f3;
            emotePose.leftArmPitch = f4 * 0.12F;
            emotePose.leftArmRoll = -0.12F;
            emotePose.headYaw = f4 * 0.2F;
            emotePose.headRoll = -0.1F * f3;
            emotePose.headPitch = -0.05F;
            emotePose.bodyYaw = f4 * 0.07F;
            emotePose.bodyRoll = f4 * 0.03F;
        }
    },
    FLOSS("Floss", 4.0F) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            float f3 = MathHelper.sin(f2 * 7.5F);
            float f4 = (MathHelper.cos(f2 * 15.0F) + 1.0F) * 0.5F;
            emotePose.rightArmRoll = 0.55F + f3 * 0.85F;
            emotePose.leftArmRoll = 0.55F + f3 * 0.85F;
            emotePose.rightArmPitch = -0.55F;
            emotePose.leftArmPitch = -0.55F;
            emotePose.bodyYaw = -f3 * 0.38F;
            emotePose.bodyRoll = f3 * 0.06F;
            emotePose.bodyPitch = 0.1F;
            emotePose.headYaw = f3 * 0.18F;
            emotePose.rightLegPitch = -0.28F - f4 * 0.12F;
            emotePose.leftLegPitch = -0.28F - f4 * 0.12F;
            emotePose.rightLegRoll = f3 * 0.1F;
            emotePose.leftLegRoll = f3 * 0.1F;
        }
    },
    DISCO("Disco", 3.6F) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            float value = f2 * 5.2F;
            float delta = MathHelper.clamp(MathHelper.sin(value * 0.5F) * 2.5F, -1.0F, 1.0F) * 0.5F + 0.5F;
            float f3 = MathHelper.sin(value);
            emotePose.rightArmPitch = MathHelper.lerp(delta, -0.15F, -3.0F);
            emotePose.rightArmRoll = MathHelper.lerp(delta, 0.15F, 0.42F);
            emotePose.rightArmYaw = MathHelper.lerp(delta, 0.0F, -0.35F);
            emotePose.leftArmPitch = MathHelper.lerp(delta, -3.0F, -0.15F);
            emotePose.leftArmRoll = MathHelper.lerp(delta, -0.42F, -0.15F);
            emotePose.leftArmYaw = MathHelper.lerp(delta, 0.35F, 0.0F);
            emotePose.bodyYaw = (delta - 0.5F) * 0.55F;
            emotePose.bodyRoll = (delta - 0.5F) * -0.18F;
            emotePose.headRoll = (delta - 0.5F) * -0.32F;
            emotePose.headYaw = (delta - 0.5F) * 0.3F;
            emotePose.rightLegPitch = f3 * 0.3F;
            emotePose.leftLegPitch = -f3 * 0.3F;
            emotePose.rightLegRoll = Math.max(0.0F, f3) * 0.14F;
            emotePose.leftLegRoll = Math.min(0.0F, f3) * 0.14F;
        }
    },
    ROBOT("Robot", 4.0F) {
        private final float[][] amountArray = new float[][]{
            {-1.57F, 0.1F, 0.0F, -0.1F, 0.5F, 0.3F},
            {0.0F, 1.57F, 0.0F, -1.57F, -0.5F, -0.3F},
            {0.0F, 0.1F, -1.57F, -0.1F, 0.5F, 0.3F},
            {-3.0F, 0.3F, -3.0F, -0.3F, -0.5F, -0.3F}
        };

        @Override
        public void apply(EmotePose emotePose, float f2) {
            float f3 = f2 * 3.2F;
            int i = (int)Math.floor(f3);
            float[] floats = this.amountArray[Math.floorMod(i - 1, this.amountArray.length)];
            float[] floats2 = this.amountArray[Math.floorMod(i, this.amountArray.length)];
            float delta = Emote.smoothstep((f3 - i) * 7.0F);
            emotePose.rightArmPitch = MathHelper.lerp(delta, floats[0], floats2[0]);
            emotePose.rightArmRoll = MathHelper.lerp(delta, floats[1], floats2[1]);
            emotePose.leftArmPitch = MathHelper.lerp(delta, floats[2], floats2[2]);
            emotePose.leftArmRoll = MathHelper.lerp(delta, floats[3], floats2[3]);
            emotePose.headYaw = MathHelper.lerp(delta, floats[4], floats2[4]);
            emotePose.bodyYaw = MathHelper.lerp(delta, floats[5], floats2[5]);
            emotePose.headPitch = (i % 2 == 0 ? 0.12F : -0.12F) * delta;
        }
    },
    JACKS("Jacks", 3.2F) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            float f3 = (MathHelper.sin(f2 * 8.0F) + 1.0F) * 0.5F;
            float f4 = f3 * f3 * (3.0F - 2.0F * f3);
            emotePose.rightArmRoll = f4 * 2.85F;
            emotePose.leftArmRoll = -f4 * 2.85F;
            emotePose.rightLegRoll = f4 * 0.45F;
            emotePose.leftLegRoll = -f4 * 0.45F;
            emotePose.headPitch = -0.12F * f4;
            emotePose.bodyPitch = 0.04F - 0.04F * f4;
        }
    },
    VICTORY("Victory", 3.6F) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            float f3 = Emote.smoothstep(f2 * 3.0F);
            float f4 = Math.abs(MathHelper.sin(f2 * 5.0F));
            emotePose.rightArmRoll = (2.45F + f4 * 0.22F) * f3;
            emotePose.leftArmRoll = -(2.45F + f4 * 0.22F) * f3;
            emotePose.rightArmPitch = -0.2F * f3;
            emotePose.leftArmPitch = -0.2F * f3;
            emotePose.headPitch = -0.28F * f3;
            emotePose.bodyPitch = -0.08F * f3 - f4 * 0.04F;
            emotePose.rightLegRoll = 0.12F;
            emotePose.leftLegRoll = -0.12F;
            emotePose.rightLegPitch = MathHelper.sin(f2 * 5.0F) * 0.1F;
            emotePose.leftLegPitch = -MathHelper.sin(f2 * 5.0F) * 0.1F;
        }
    },
    LOVE("Love", 3.4F) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            float f3 = Emote.smoothstep(f2 * 2.5F);
            float f4 = (float)Math.pow(Math.max(0.0, (double)MathHelper.sin(f2 * 6.0F)), 3.0) * 0.1F;
            float f5 = MathHelper.sin(f2 * 2.0F);
            emotePose.rightArmPitch = (-2.65F - f4) * f3;
            emotePose.leftArmPitch = (-2.65F - f4) * f3;
            emotePose.rightArmYaw = -0.6F * f3;
            emotePose.leftArmYaw = 0.6F * f3;
            emotePose.rightArmRoll = (0.5F + f4) * f3;
            emotePose.leftArmRoll = -(0.5F + f4) * f3;
            emotePose.headRoll = f5 * 0.15F;
            emotePose.headPitch = -0.12F;
            emotePose.bodyRoll = f5 * 0.06F;
            emotePose.bodyYaw = f5 * 0.08F;
        }
    },
    MOONWALK("Moonwalk", 4.0F) {
        @Override
        public void apply(EmotePose emotePose, float f2) {
            float value = f2 * 3.0F;
            float f3 = MathHelper.sin(value);
            float f4 = Emote.smoothstep(f2 * 3.0F);
            emotePose.rightLegPitch = f3 * 0.5F * f4;
            emotePose.leftLegPitch = -f3 * 0.5F * f4;
            emotePose.bodyPitch = -0.1F * f4;
            emotePose.headPitch = -0.1F * f4;
            emotePose.headYaw = MathHelper.sin(f2 * 1.2F) * 0.3F;
            emotePose.rightArmPitch = -2.0F * f4;
            emotePose.rightArmRoll = 0.3F * f4;
            emotePose.rightArmYaw = -0.5F * f4;
            emotePose.leftArmPitch = -f3 * 0.35F;
            emotePose.leftArmRoll = -0.2F;
        }
    },
    GREEDY(
        "Greedy",
        BoneCurve.of(
            108.0F,
            BoneCurves::greedySway,
            BoneCurves::greedyPop,
            BoneCurves::greedyFlip,
            BoneCurve.mirrored(BoneCurves::greedySway),
            BoneCurves::greedyPop,
            BoneCurve.mirrored(BoneCurves::greedyFlip)
        )
    ),
    TAKE_THE_L(
        "Take the L",
        BoneCurve.of(
            120.0F,
            BoneCurves::lForehead,
            BoneCurves::lShake,
            BoneCurves::lSwing,
            BoneCurve.mirrored(BoneCurves::lForehead),
            BoneCurves::lShake,
            BoneCurve.mirrored(BoneCurves::lSwing)
        )
    ),
    ORANGE_JUSTICE(
        "Orange Justice",
        BoneCurve.of(
            128.0F,
            BoneCurves::orangeArms,
            BoneCurves::orangeKick,
            BoneCurves::orangeTwist,
            BoneCurves::orangeArms,
            BoneCurves::orangeKick,
            BoneCurve.mirrored(BoneCurves::orangeTwist)
        )
    ),
    DEFAULT_DANCE(
        "Default Dance",
        BoneCurve.of(
            118.0F,
            BoneCurves::defaultPump,
            BoneCurves::defaultSnake,
            BoneCurves::defaultBump,
            BoneCurve.mirrored(BoneCurves::defaultPump),
            BoneCurves::defaultSnake,
            BoneCurve.mirrored(BoneCurves::defaultBump)
        )
    ),
    DAB("Dab", BoneCurve.of(130.0F, BoneCurves::dab, BoneCurves::celebrate, BoneCurves::dab, BoneCurves::defaultBump)),
    GRIDDY(
        "Griddy",
        BoneCurve.of(
            140.0F,
            BoneCurves::griddyStep,
            BoneCurves::griddyWide,
            BoneCurves::griddyLean,
            BoneCurve.mirrored(BoneCurves::griddyStep),
            BoneCurves::griddyWide,
            BoneCurve.mirrored(BoneCurves::griddyLean)
        )
    ),
    RENEGADE(
        "Renegade",
        BoneCurve.of(
            96.0F, BoneCurves.RENEGADE_A, BoneCurves.RENEGADE_B, BoneCurves.RENEGADE_A, BoneCurve.mirrored(BoneCurves.RENEGADE_B)
        )
    ),
    TUT(
        "Tut",
        BoneCurve.of(
            110.0F, BoneCurves.TUT_A, BoneCurves.TUT_B, BoneCurve.mirrored(BoneCurves.TUT_A), BoneCurve.mirrored(BoneCurves.TUT_B)
        )
    ),
    GANGNAM(
        "Gangnam Style",
        BoneCurve.of(
            132.0F,
            BoneCurves::gangnamRide,
            BoneCurves::gangnamLasso,
            BoneCurves::gangnamCross,
            BoneCurves::gangnamRide,
            BoneCurves::gangnamLasso,
            BoneCurves::gangnamCross
        )
    ),
    MACARENA(
        "Macarena",
        BoneCurve.of(
            103.0F, BoneCurves.MACARENA_ARMS_OUT, BoneCurves.MACARENA_ARMS_UP, BoneCurves.MACARENA_HIPS, BoneCurves.MACARENA_SWAY
        )
    ),
    YMCA("YMCA", BoneCurve.of(130.0F, BoneCurves.YMCA_YM, BoneCurves.YMCA_CA, BoneCurves.YMCA_YM, BoneCurves.YMCA_CA)),
    SHUFFLE(
        "Shuffle",
        BoneCurve.of(
            128.0F,
            BoneCurves::shuffleRun,
            BoneCurves::shuffleSlide,
            BoneCurve.mirrored(BoneCurves::shuffleRun),
            BoneCurves::shuffleSlide
        )
    ),
    SPRINKLER(
        "Sprinkler",
        BoneCurve.of(
            120.0F,
            BoneCurves.SPRINKLER_OUT,
            BoneCurves.SPRINKLER_BACK,
            BoneCurve.mirrored(BoneCurves.SPRINKLER_OUT),
            BoneCurve.mirrored(BoneCurves.SPRINKLER_BACK)
        )
    ),
    THRILLER(
        "Thriller",
        BoneCurve.of(
            118.0F,
            BoneCurves::thrillerShamble,
            BoneCurves::thrillerClaw,
            BoneCurve.mirrored(BoneCurves::thrillerShamble),
            BoneCurves::thrillerClaw
        )
    ),
    TWIRL(
        "Twirl",
        BoneCurve.of(
            120.0F,
            BoneCurves::twirlSpin,
            BoneCurves::greedySway,
            BoneCurve.mirrored(BoneCurves::twirlSpin),
            BoneCurve.mirrored(BoneCurves::greedySway)
        )
    );

    private final String title;
    private final float duration;
    private final BoneCurve boneCurve;
    private final EmoteProp prop;

    private Emote(String title, float duration) {
        this.title = title;
        this.duration = duration;
        this.boneCurve = null;
        this.prop = EmoteProp.NONE;
    }

    private Emote(String title, float duration, EmoteProp prop) {
        this.title = title;
        this.duration = duration;
        this.boneCurve = null;
        this.prop = prop;
    }

    private Emote(String title, BoneCurve boneCurve) {
        this.title = title;
        this.duration = boneCurve.duration();
        this.boneCurve = boneCurve;
        this.prop = EmoteProp.NONE;
    }

    public String getTitle() {
        return this.title;
    }

    public float getDuration() {
        return this.duration;
    }

    public EmoteProp getProp() {
        return this.prop;
    }

    public void apply(EmotePose emotePose, float f) {
        this.boneCurve.apply(emotePose, f);
    }

    private static float smoothstep(float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        return f * f * (3.0F - 2.0F * f);
    }
}
