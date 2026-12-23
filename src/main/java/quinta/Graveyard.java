package quinta;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The tame animals and servants that died, so that their owner can call them back. The last one comes back first. */
public class Graveyard extends SavedData {
    private static final int MOST = 5;

    private final Map<UUID, ListTag> graves = new HashMap<>();

    static Graveyard of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Graveyard::load, Graveyard::new, "quinta_graveyard");
    }

    private static Graveyard load(CompoundTag tag) {
        Graveyard graveyard = new Graveyard();
        for (Tag entry : tag.getList("Owners", Tag.TAG_COMPOUND)) {
            CompoundTag owner = (CompoundTag) entry;
            graveyard.graves.put(owner.getUUID("Owner"), owner.getList("Pets", Tag.TAG_COMPOUND));
        }
        return graveyard;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag owners = new ListTag();
        graves.forEach((id, pets) -> {
            CompoundTag owner = new CompoundTag();
            owner.putUUID("Owner", id);
            owner.put("Pets", pets);
            owners.add(owner);
        });
        tag.put("Owners", owners);
        return tag;
    }

    /** Remembers somebody who dies, if it belongs to a player. */
    void bury(LivingEntity dead) {
        if (!(dead instanceof Animal) || !(dead instanceof OwnableEntity pet) || pet.getOwnerUUID() == null) return;
        CompoundTag tag = new CompoundTag();
        if (!dead.saveAsPassenger(tag)) return;
        Ritual.strip(tag);
        CompoundTag grave = new CompoundTag();
        grave.put("Pet", tag);
        grave.putString("Name", Component.Serializer.toJson(dead.getName()));
        ListTag pets = graves.computeIfAbsent(pet.getOwnerUUID(), id -> new ListTag());
        pets.add(grave);
        if (pets.size() > MOST) pets.remove(0);
        setDirty();
    }

    /** The name of the one that comes back first, or null. */
    Component last(Player owner) {
        ListTag pets = graves.get(owner.getUUID());
        return pets == null ? null : Component.Serializer.fromJson(pets.getCompound(pets.size() - 1).getString("Name"));
    }

    /** Takes the last one out of its grave, as healthy as it ever was. It is not in the world yet. */
    Entity raise(ServerLevel level, Player owner) {
        ListTag pets = graves.get(owner.getUUID());
        if (pets == null) return null;
        CompoundTag grave = pets.getCompound(pets.size() - 1);
        pets.remove(pets.size() - 1);
        if (pets.isEmpty()) graves.remove(owner.getUUID());
        setDirty();
        Entity pet = EntityType.create(grave.getCompound("Pet"), level).orElse(null);
        if (pet instanceof LivingEntity living) living.setHealth(living.getMaxHealth());
        return pet;
    }
}
