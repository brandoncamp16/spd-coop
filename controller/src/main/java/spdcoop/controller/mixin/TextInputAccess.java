package spdcoop.controller.mixin;

import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.watabou.noosa.TextInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TextInput.class)
public interface TextInputAccess {
	@Accessor("textField") TextField spdcoop$field();
}
