package yesman.epicfight.mixin.client;

import net.minecraft.client.KeyboardHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Blocks all Minecraft F3 debug overlays and F3+<key> shortcuts (F3, F3+B, F3+G, F3+H, F3+N, F3+F4, etc.)
 * to prevent players from exploiting debug information.
 */
@Mixin(value = KeyboardHandler.class)
public abstract class MixinKeyboardHandler {
	@Shadow
	private long debugCrashKeyTime = -1L;

	@Inject(at = @At("HEAD"), method = "keyPress(JIIII)V", cancellable = true)
	private void epicfight$blockF3Key(long windowPointer, int key, int scanCode, int action, int modifiers, CallbackInfo ci) {
		if (key == GLFW.GLFW_KEY_F3) {
			ci.cancel();
		}
	}

	@Inject(at = @At(value = "HEAD"), method = "handleDebugKeys(I)Z", cancellable = true)
	private void epicfight$handleDebugKeys(int key, CallbackInfoReturnable<Boolean> info) {
		info.setReturnValue(false);
		info.cancel();
	}

	@Shadow
    public void debugFeedbackTranslated(String p_90914_, Object... p_90915_) {}
}