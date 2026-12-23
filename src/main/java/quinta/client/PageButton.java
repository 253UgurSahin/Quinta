package quinta.client;

import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** A pointing hand that turns the page. */
final class PageButton extends ImageButton {
    PageButton(int x, int y, boolean forward, Runnable turn) {
        super(x, y, 17, 11, forward ? 32 : 49, 232, 11, GrimoireScreen.SHEET, GrimoireScreen.SHEET_WIDTH,
                GrimoireScreen.SHEET_HEIGHT, button -> turn.run(), Component.translatable("gui.quinta.turn_page"));
    }

    @Override
    public void playDownSound(SoundManager sounds) {
        sounds.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }
}
