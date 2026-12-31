package zelesta.topka.other.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Arm;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.HoldMyItems;
import zelesta.topka.features.module.impl.render.ViewModel;

@Environment(EnvType.CLIENT)
public interface HandPoseModule {
    SliderSetting poseX(Arm arm);

    default float poseXDirection(Arm arm) {
        return 1.0F;
    }

    SliderSetting poseY(Arm arm);

    SliderSetting poseScale(Arm arm);

    void resetPose(Arm arm);

    Module poseModule();

    static HandPoseModule active() {
        ViewModel viewModel = ViewModel.get();
        if (viewModel != null && viewModel.isEnabled()) {
            return viewModel;
        } else {
            HoldMyItems holdMyItems = HoldMyItems.get();
            return holdMyItems != null && holdMyItems.isEnabled() ? holdMyItems : null;
        }
    }
}
