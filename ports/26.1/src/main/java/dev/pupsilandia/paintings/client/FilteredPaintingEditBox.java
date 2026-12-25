package dev.pupsilandia.paintings.client;

import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;

final class FilteredPaintingEditBox extends EditBox {
    private final Predicate<String> accepted;
    private int highlightPosition;
    private int maximumLength;

    FilteredPaintingEditBox(Font font, int x, int y, int width, int height, Component label, int limit,
                            Predicate<String> accepted) {
        super(font, x, y, width, height, label);
        this.accepted = accepted;
        setMaxLength(limit);
    }

    @Override
    public void setValue(String value) {
        if (accepted.test(value)) {
            super.setValue(value);
        }
    }

    @Override
    public void setMaxLength(int length) {
        maximumLength = length;
        super.setMaxLength(length);
    }

    @Override
    public void setHighlightPos(int position) {
        super.setHighlightPos(position);
        // EditBox changes its private selection anchor through this method.
        highlightPosition = Mth.clamp(position, 0, getValue().length());
    }

    @Override
    public void insertText(String text) {
        String value = getValue();
        int cursor = getCursorPosition();
        int start = Math.min(cursor, highlightPosition);
        int end = Math.max(cursor, highlightPosition);
        int limit = maximumLength - value.length() + end - start;
        if (limit <= 0) {
            return;
        }
        String insertion = StringUtil.filterText(text);
        if (insertion.length() > limit) {
            if (Character.isHighSurrogate(insertion.charAt(limit - 1))) {
                limit--;
            }
            insertion = insertion.substring(0, limit);
        }
        if (accepted.test(value.substring(0, start) + insertion + value.substring(end))) {
            super.insertText(insertion);
        }
    }

    @Override
    public void deleteCharsToPos(int position) {
        int cursor = getCursorPosition();
        if (highlightPosition != cursor) {
            insertText("");
            return;
        }
        String value = getValue();
        int target = Mth.clamp(position, 0, value.length());
        int start = Math.min(cursor, target);
        int end = Math.max(cursor, target);
        if (accepted.test(value.substring(0, start) + value.substring(end))) {
            super.deleteCharsToPos(target);
        }
    }
}
