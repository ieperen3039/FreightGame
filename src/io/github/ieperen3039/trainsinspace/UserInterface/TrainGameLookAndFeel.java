package io.github.ieperen3039.trainsinspace.UserInterface;

import io.github.ieperen3039.ngn.Core.RenderManager;
import io.github.ieperen3039.ngn.DataStructures.Generic.Color4f;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NGFont.TextType;
import io.github.ieperen3039.ngn.UserInterface.Rendering.NVGOverlay;
import io.github.ieperen3039.ngn.UserInterface.Rendering.SFrameLookAndFeel;
import io.github.ieperen3039.ngn.Version;
import org.joml.Vector2i;
import org.joml.Vector2ic;

import java.nio.ByteBuffer;
import java.util.EnumSet;

import static io.github.ieperen3039.ngn.UserInterface.Rendering.NVGOverlay.Alignment.*;

/**
 * Flat slate plates with chamfered corners; toggle buttons are Windows-95 style bevels that pop out and in.
 * Colour roles: brass/amber = interactive or emphasised, teal = read-only data.
 */
public class TrainGameLookAndFeel implements SFrameLookAndFeel {
    public static final NGFont FONT = NGFont.LUCIDA_CONSOLE;
    public static final int TEXT_SIZE_REGULAR = 12;
    public static final int TEXT_SIZE_LARGE = 16;

    /** size of the cut corners in pixels */
    public static final int STROKE_WIDTH = 2;
    public static final int CHAMFER = 10;
    public static final int PANEL_CHAMFER = CHAMFER + 2;
    public static final int INHERENT_MARGIN = 2;

    // plates are a single flat colour
    public static final Color4f PANEL_COLOR = Color4f.hex(0x1f2630);
    public static final Color4f FIELD_COLOR = Color4f.hex(0x151a21);
    public static final Color4f BUTTON_COLOR = Color4f.hex(0x2a3340);
    public static final Color4f BUTTON_HOVER_COLOR = Color4f.hex(0x344052);
    public static final Color4f BUTTON_DISABLED_COLOR = Color4f.hex(0x232b36);

    // bevel edges, only used on things that can be pressed
    public static final Color4f BEVEL_LIGHT = Color4f.hex(0x4a5a6e);
    public static final Color4f BEVEL_DARK = Color4f.hex(0x12171d);

    public static final Color4f TEXT_COLOR = Color4f.hex(0xd7dee7);
    public static final Color4f TEXT_DISABLED_COLOR = Color4f.hex(0x5a6678);
    public static final Color4f TEXT_EMPHASIS_COLOR = Color4f.hex(0xe8b860); // brass
    public static final Color4f PROGRESS_FILL_COLOR = Color4f.hex(0x6fe0c8); // phosphor teal

    private NVGOverlay.Painter painter;

    @Override
    public void init(RenderManager root, NVGOverlay.FontLoader fontLoader) {
        fontLoader.loadFont(FONT);
    }

    @Override
    public void setPainter(NVGOverlay.Painter painter) {
        this.painter = painter;
        painter.setFillColor(PANEL_COLOR);
        painter.setStroke(BEVEL_DARK, 0);
    }

    @Override
    public void draw(UIComponentType type, UIState state, Vector2ic pos, Vector2ic size, Color4f color) {
        int x = pos.x() + INHERENT_MARGIN;
        int y = pos.y() + INHERENT_MARGIN;
        int width = size.x() - 2 * INHERENT_MARGIN;
        int height = size.y() - 2 * INHERENT_MARGIN;

        switch (type) {
            case SCROLL_BAR_BACKGROUND:
                chamfered(x, y, width, height, 0, FIELD_COLOR);
                break;

            case BUTTON:
            case ICON_BUTTON:
            case SCROLL_BAR_DRAG_ELEMENT:
            case DROP_DOWN_HEAD:
                chamfered(x, y, width, height, CHAMFER, color == null ? getColor(state) : color);
                break;

            case TOGGLE_BUTTON:
                chamfered(x, y, width, height, CHAMFER, color == null ? getColor(state) : color);
                // popped out normally, popped in while held
                bevel(x, y, width, height, state != UIState.ACTIVATED);
                break;

            case INPUT_FIELD:
            case DROP_DOWN_OPTION_FIELD:
                chamfered(x, y, width, height, CHAMFER / 2, color == null ? FIELD_COLOR : color);
                bevel(x, y, width, height, false);
                break;

            case PROGRESS_BAR:
                chamfered(x, y, width, height, 0, FIELD_COLOR);
                bevel(x, y, width, height, false);
                break;

            case PROGRESS_BAR_FILL:
                chamfered(x, y, width, height, 0, color == null ? PROGRESS_FILL_COLOR : color);
                break;

            case FRAME_HEADER:
            case PANEL:
            default:
                chamfered(x, y, width, height, PANEL_CHAMFER, color == null ? PANEL_COLOR : color);
        }
    }

    private static Color4f getColor(UIState state) {
        return switch (state) {
            case ENABLED -> BUTTON_COLOR;
            case HOVERED -> BUTTON_HOVER_COLOR;
            case ACTIVATED -> BUTTON_COLOR;
            case DISABLED -> BUTTON_DISABLED_COLOR;
        };
    }

    /** a flat filled rectangle with cut corners */
    private void chamfered(int x, int y, int width, int height, int cut, Color4f color) {
        if (width <= 0 || height <= 0)
            return;

        int c = Math.min(cut, Math.min(width, height) / 2);
        int xMax = x + width;
        int yMax = y + height;

        painter.polygon(color, color, 0,
                new Vector2i(x + c, y),
                new Vector2i(xMax, y),
                new Vector2i(xMax, yMax - c),
                new Vector2i(xMax - c, yMax),
                new Vector2i(x, yMax),
                new Vector2i(x, y + c)
        );
    }

    /**
     * draws the two-tone edge along the straight parts of the plate.
     * @param raised if true, light on top-left and dark on bottom-right; reversed otherwise
     */
    private void bevel(int x, int y, int width, int height, boolean raised) {
        if (width <= 2 * CHAMFER || height <= 2 * CHAMFER)
            return;

        Color4f topLeft = raised ? BEVEL_LIGHT : BEVEL_DARK;
        Color4f bottomRight = raised ? BEVEL_DARK : BEVEL_LIGHT;
        int xMax = x + width - 1;
        int yMax = y + height - 1;
        int c = CHAMFER;

        // top edge, chamfer, left edge
        painter.line(
                STROKE_WIDTH, topLeft,
                new Vector2i(xMax, y),
                new Vector2i(x + c, y),
                new Vector2i(x, y + c),
                new Vector2i(x, yMax)
        );
        // bottom edge, chamfer, right edge
        painter.line(
                STROKE_WIDTH, bottomRight,
                new Vector2i(xMax, y),
                new Vector2i(xMax, yMax - c),
                new Vector2i(xMax - c, yMax),
                new Vector2i(x, yMax)
        );
    }

    @Override
    public void drawText(UIComponentType parentType, Vector2ic pos, Vector2ic size, String text, TextType type,
            Alignment align) {
        if (text == null || text.isEmpty())
            return;

        int x = pos.x();
        int y = pos.y();
        int width = size.x();
        int height = size.y();
        int actualSize = TEXT_SIZE_REGULAR;
        Color4f textColor = TEXT_COLOR;
        NGFont font = FONT;

        switch (type) {
            case TITLE:
                actualSize = TEXT_SIZE_LARGE;
                break;
            case EMPHASIS:
                textColor = TEXT_EMPHASIS_COLOR;
                break;
            default:
                break;
        }

        switch (align) {
            case LEFT_MIDDLE:
                painter.text(x, y + (height / 2), actualSize,
                        font, EnumSet.of(ALIGN_LEFT), textColor, text, width);
                break;
            case LEFT_TOP:
                painter.text(x, y, actualSize,
                        font, EnumSet.of(ALIGN_TOP, ALIGN_LEFT), textColor, text, width);
                break;
            case CENTER_MIDDLE:
                painter.text(x, y + (height / 2), actualSize,
                        font, EnumSet.noneOf(NVGOverlay.Alignment.class), textColor, text, width);
                break;
            case CENTER_TOP:
                painter.text(x, y, actualSize,
                        font, EnumSet.of(ALIGN_TOP), textColor, text, width);
                break;
            case RIGHT_MIDDLE:
                painter.text(x, y + (height / 2), actualSize,
                        font, EnumSet.of(ALIGN_RIGHT), textColor, text, width);
                break;
            case RIGHT_TOP:
                painter.text(x, y, actualSize,
                        font, EnumSet.of(ALIGN_TOP, ALIGN_RIGHT), textColor, text, width);
                break;
            default:
                throw new IllegalArgumentException(align.toString());
        }
    }

    @Override
    public int createImage(ByteBuffer buffer, int width, int height) {
        return painter.createImageFromBuffer(buffer, width, height);
    }

    @Override
    public void drawImage(Vector2ic pos, int imageWidth, int imageHeight, int imageId) {
        painter.drawImage(imageId, pos.x(), pos.y(), imageWidth, imageHeight, 0, 1.0f);
    }

    @Override
    public int getTextWidth(String text, NGFont.TextType textType) {
        int actualSize = (textType == TextType.TITLE) ? TEXT_SIZE_LARGE : TEXT_SIZE_REGULAR;
        return painter.getTextWidth(text, actualSize, FONT);
    }

    @Override
    public void cleanup() {
        painter = null;
    }

    @Override
    public void renderGl(Runnable action) {
        painter.render(action);
    }

    @Override
    public Version getVersionNumber() {
        return new Version(0, 0);
    }
}
