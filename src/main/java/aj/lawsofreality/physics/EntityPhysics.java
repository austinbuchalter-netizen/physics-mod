package aj.lawsofreality.physics;

import java.util.List;

import aj.lawsofreality.field.FieldManager;
import aj.lawsofreality.field.PhysicsField;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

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

		List<PhysicsField> fields = fieldsAround(entity);
		return fields.isEmpty() ? 1.0 : GravityPhysics.multiplier(fields, entity.position());
	}

	public static float groundFriction(LivingEntity entity, float vanilla) {
		// Creative flight moves through the walking code too. Without friction it would become uncontrollably fast.
		if (entity instanceof Player player && player.getAbilities().flying) {
			return vanilla;
		}

		List<PhysicsField> fields = fieldsAround(entity);
		return fields.isEmpty() ? vanilla : (float) FrictionPhysics.groundFriction(vanilla, fields, entity.position());
	}

	public static double itemRetention(ItemEntity item, double vanilla) {
		// Swimming ignores friction fields, so floating items do as well.
		if (item.isInWater() || item.isInLava()) {
			return vanilla;
		}

		List<PhysicsField> fields = fieldsAround(item);
		return fields.isEmpty() ? vanilla : FrictionPhysics.retention(vanilla, fields, item.position());
	}

	private static List<PhysicsField> fieldsAround(Entity entity) {
		return FieldManager.fieldsAt(entity.level(), entity.position());
	}
}
