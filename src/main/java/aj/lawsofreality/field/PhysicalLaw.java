package aj.lawsofreality.field;

import java.util.Arrays;
import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * A law that a field can impose. The serialized names are written into saved worlds and must not change.
 * To add a law, add a constant here and handle its category where effects are calculated.
 */
public enum PhysicalLaw implements StringRepresentable {
	GRAVITY_NULLIFICATION("gravity_nullification", LawCategory.GRAVITY),
	GRAVITY_INVERSION("gravity_inversion", LawCategory.GRAVITY),
	NORMAL_GRAVITY("normal_gravity", LawCategory.GRAVITY),
	LOW_FRICTION("low_friction", LawCategory.FRICTION),
	HIGH_FRICTION("high_friction", LawCategory.FRICTION);

	public static final Codec<PhysicalLaw> CODEC = StringRepresentable.fromEnum(PhysicalLaw::values);
	public static final List<PhysicalLaw> ALL = List.of(values());

	private final String name;
	private final LawCategory category;

	PhysicalLaw(String name, LawCategory category) {
		this.name = name;
		this.category = category;
	}

	public static List<PhysicalLaw> in(LawCategory category) {
		return Arrays.stream(values()).filter(law -> law.category == category).toList();
	}

	public LawCategory category() {
		return category;
	}

	public Component displayName() {
		return Component.translatable("law.laws-of-reality." + name);
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
