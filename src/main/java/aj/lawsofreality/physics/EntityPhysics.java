package aj.lawsofreality.physics;

import java.util.List;

import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicsField;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;

/** Connects entities to the fields around them. Called by the mixins on both the server and the client. */
public final class EntityPhysics {
	private EntityPhysics() {
	}

	/** Fields act on players, mobs and dropped items. */
	public static boolean isAffected(Entity entity) {
		return entity instanceof LivingEntity || entity instanceof ItemEntity;
	}

	public static double gravityMultiplier(Entity entity) {
		if (!isAffected(entity)) {
			return 1.0;
		}

		List<PhysicsField> fields = FieldManager.fieldsAt(entity.level(), entity.position());
		return fields.isEmpty() ? 1.0 : GravityPhysics.multiplier(fields, entity.position());
	}
}
