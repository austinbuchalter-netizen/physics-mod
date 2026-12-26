package aj.lawsofreality.field;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import aj.lawsofreality.LawsOfReality;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Tracks every field whose machine is loaded in one dimension.
 *
 * <p>The server's manager decides what happens. Each client has its own copy for its current dimension, filled from the
 * machines the server sends, because the game calculates a player's own movement on their client.
 *
 * <p>The manager is attached to the level itself, so it disappears with the level when a world closes and can never
 * leak fields into the next world. It is not saved: machines own their settings and register again when they load.
 */
public final class FieldManager {
	private static final AttachmentType<FieldManager> ATTACHMENT =
			AttachmentRegistry.createDefaulted(LawsOfReality.id("field_manager"), FieldManager::new);

	private final Map<UUID, PhysicsField> fields = new HashMap<>();
	/** Holds only operating fields, so switched-off machines cost nothing during lookups. */
	private final FieldIndex index = new FieldIndex();

	private FieldManager() {
	}

	/** Loads this class, which registers the attachment. */
	public static void initialize() {
	}

	public static FieldManager get(Level level) {
		return level.getAttachedOrCreate(ATTACHMENT);
	}

	/** The operating fields that contain a position. Cheap enough to call for every moving entity on every tick. */
	public static List<PhysicsField> fieldsAt(Level level, Vec3 position) {
		FieldManager manager = level.getAttached(ATTACHMENT);
		return manager == null ? List.of() : manager.fieldsAt(position);
	}

	/** Adds a field, or replaces the previous snapshot with the same ID. */
	public void update(PhysicsField field) {
		PhysicsField previous = fields.put(field.id(), field);

		if (field.equals(previous)) {
			return;
		}

		if (previous != null && previous.isOperating()) {
			index.remove(previous);
		}

		if (field.isOperating()) {
			index.add(field);
		}
	}

	/** Removes the field with this ID, but only if it still belongs to the given machine. */
	public void remove(UUID id, BlockPos source) {
		PhysicsField field = fields.get(id);

		if (field != null && field.source().equals(source)) {
			fields.remove(id);

			if (field.isOperating()) {
				index.remove(field);
			}
		}
	}

	/** True if another loaded machine already uses this ID, which happens when a machine is copied with its data. */
	public boolean isUsedElsewhere(UUID id, BlockPos source) {
		PhysicsField field = fields.get(id);
		return field != null && !field.source().equals(source);
	}

	public @Nullable PhysicsField get(UUID id) {
		return fields.get(id);
	}

	/** Every loaded field, including those that are switched off. */
	public Collection<PhysicsField> all() {
		return Collections.unmodifiableCollection(fields.values());
	}

	/** The operating fields that contain a position, always in the same order. */
	public List<PhysicsField> fieldsAt(Vec3 position) {
		return index.at(position.x, position.y, position.z);
	}

	/** The operating fields that intersect the given field. */
	public List<PhysicsField> overlapping(PhysicsField field) {
		return index.overlapping(field);
	}

	/** Entities whose position is inside the field. Uses the game's own entity sections, not a world scan. */
	public static List<Entity> entitiesIn(ServerLevel level, PhysicsField field) {
		return level.getEntities((Entity) null, field.bounds(), entity -> field.contains(entity.position()));
	}
}
