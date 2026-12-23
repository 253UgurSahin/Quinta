package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The wheel and the ball. Everybody at the table plays along, so when there are others the ball waits a moment for them. */
public class RouletteBlockEntity extends GameBlockEntity {
    public static final int LENGTH = 130;
    /** Ticks that the ball waits for the others. */
    public static final int LAST_CALL = 200;
    /** So many of the last numbers are on the table. */
    public static final int REMEMBERED = 8;

    /** Where the ball fell each time, the last one first. */
    private final List<Integer> numbers = new ArrayList<>();
    /** What is on the table now, for each player. Nothing is taken before the ball rolls, so walking away is free. */
    private final Map<UUID, Map<Integer, Long>> bets = new HashMap<>();
    private int waiting;

    public RouletteBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.ROULETTE_ENTITY.get(), pos, state, LENGTH);
    }

    /** The last numbers, the newest first. While the ball rolls, that is where it is going. */
    public List<Integer> numbers() {
        return numbers;
    }

    public int number() {
        return numbers.isEmpty() ? 0 : numbers.get(0);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new RouletteMenu(id, inventory, this);
    }

    // ---- the bets ----

    private List<ServerPlayer> playersAround() {
        return ((ServerLevel) level).players().stream().filter(player -> player.containerMenu instanceof RouletteMenu menu && menu.game() == this).toList();
    }

    public boolean hasBet(Player player) {
        return bets.containsKey(player.getUUID());
    }

    /** Ticks until the ball rolls, or 0 when nobody has bet. */
    public int waiting() {
        return waiting;
    }

    /** Puts the bets of one player on the table. For each place it says how much. */
    public boolean bet(ServerPlayer player, Map<Integer, Long> placed) {
        if (hasBet(player) || !canBet(player, Roulette.total(placed))) return false;
        for (var bet : placed.entrySet()) {
            if (bet.getKey() < 0 || bet.getKey() >= Roulette.PLACES || bet.getValue() <= 0) return false;
        }
        bets.put(player.getUUID(), Map.copyOf(placed));
        if (waiting == 0) waiting = LAST_CALL;
        rollWhenReady();
        return true;
    }

    private void rollWhenReady() {
        List<ServerPlayer> players = playersAround();
        bets.keySet().removeIf(id -> players.stream().noneMatch(player -> player.getUUID().equals(id)));
        if (bets.isEmpty()) waiting = 0;
        else if (waiting <= 1 || players.stream().allMatch(this::hasBet)) roll(level.random.nextInt(Roulette.NUMBERS));
    }

    /** Takes the bets, pays the winners and lets the ball roll to this number. */
    public void roll(int number) {
        waiting = 0;
        numbers.add(0, number);
        while (numbers.size() > REMEMBERED) numbers.remove(numbers.size() - 1);
        for (ServerPlayer player : playersAround()) {
            Map<Integer, Long> placed = bets.get(player.getUUID());
            // Somebody may have spent it in the meantime.
            if (placed == null || !canBet(player, Roulette.total(placed))) continue;
            settle(player, Roulette.total(placed), Roulette.win(placed, number), Roulette.best(placed, number));
        }
        bets.clear();
        begin();
    }

    @Override
    void tick() {
        super.tick();
        if (level.isClientSide || waiting == 0) return;
        waiting--;
        rollWhenReady();
    }

    // ---- the show ----

    /** The angle of the wheel in degrees. It always stops where it began. */
    public float wheel(float partialTick) {
        float left = 1 - time(partialTick) / LENGTH;
        return -720 * left * left;
    }

    /** From 0 for the ball that lies in its pocket to 1 for the ball that runs around the edge. */
    public float height(float partialTick) {
        float time = time(partialTick) / LENGTH;
        if (time < 0.5f) return 1;
        if (time < 0.68f) return 1 - (time - 0.5f) / 0.18f * 0.7f;
        // It jumps from one pocket to another before it lies still.
        float end = (time - 0.68f) / 0.2f;
        return end >= 1 ? 0 : 0.3f * (1 - end) * Math.abs((float) Math.cos(end * Math.PI * 2.5));
    }

    /** The angle of the ball in degrees. It runs against the wheel, and turns along with it once it is in its pocket. */
    public float ball(float partialTick) {
        float left = Math.max(0, 1 - time(partialTick) / LENGTH / 0.88f);
        return wheel(partialTick) + Roulette.pocket(number()) * 360f / Roulette.NUMBERS + 1980 * left * left;
    }

    @Override
    void sounds(int time) {
        float part = (float) time / LENGTH;
        if (part < 0.55f) {
            // The ball ticks against the edge, slower and slower.
            if (time % (part < 0.25f ? 2 : part < 0.42f ? 3 : 4) == 0) hear(SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.12f, 1.9f - part);
        } else if (part < 0.88f) {
            if (time % 5 == 0) hear(SoundEvents.BONE_BLOCK_HIT, 0.5f, 1.7f);
        } else if (time == Math.ceil(LENGTH * 0.88)) {
            hear(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.2f);
        }
    }

    @Override
    Component outcome() {
        return name(number());
    }

    /** Like "17 Black". */
    public static Component name(int number) {
        return number == 0 ? Component.literal("0")
                : Component.translatable(Roulette.isRed(number) ? "gui.quinta.roulette.number.red" : "gui.quinta.roulette.number.black", number);
    }

    @Override
    void saveOutcome(CompoundTag tag) {
        tag.putIntArray("Numbers", numbers);
    }

    @Override
    void loadOutcome(CompoundTag tag) {
        numbers.clear();
        for (int number : tag.getIntArray("Numbers")) if (number >= 0 && number < Roulette.NUMBERS) numbers.add(number);
    }
}
