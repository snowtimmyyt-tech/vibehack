package dev.vibe.client.fabric;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** 50 HUD styles: 5 looks x 10 palettes. */
final class Styles {
    static final String[] LOOKS = {"Minimal", "Glass", "Neon", "Futuristic", "Premium"};
    static final String[] PALETTES = {"Violet", "Magenta", "Ocean", "Emerald", "Ruby", "Gold", "Ice", "Sunset", "Toxic", "Mono"};
    static final int[] A = {0x8B5CF6, 0xD946EF, 0x2563EB, 0x10B981, 0xEF4444, 0xF59E0B, 0x67E8F9, 0xFB7185, 0xA3E635, 0xE5E7EB};
    static final int[] B = {0xC084FC, 0xF472B6, 0x22D3EE, 0x6EE7B7, 0xF97316, 0xFDE047, 0xE0F2FE, 0xFBBF24, 0x22C55E, 0x6B7280};

    static List<String> names() {
        List<String> out = new ArrayList<>();
        for (String l : LOOKS) for (String p : PALETTES) out.add(l + " " + p);
        return out;
    }

    static void draw(DrawContext ctx, int style, int x, int y, int w, int h) {
        int a = A[style % 10], b = B[style % 10];
        int x0 = x - 3, y0 = y - 3, x1 = x + w + 3, y1 = y + h + 2;
        switch (style / 10) {
            case 0 -> ctx.fill(x0, y1 - 1, x1, y1, 0xC0000000 | a);
            case 1 -> {
                ctx.fill(x0, y0, x1, y1, 0x50000000 | a);
                ctx.fill(x0, y0, x1, y0 + 1, 0x60FFFFFF);
            }
            case 2 -> {
                for (int i = 3; i >= 1; i--) ctx.fill(x0 - i, y0 - i, x1 + i, y1 + i, 0x22000000 | a);
                ctx.fill(x0, y0, x1, y1, 0xD0080410);
                ctx.fill(x0, y0, x1, y0 + 1, 0xFF000000 | b);
                ctx.fill(x0, y1 - 1, x1, y1, 0xFF000000 | b);
            }
            case 3 -> {
                ctx.fill(x0, y0, x1, y1, 0xA0050A14);
                ctx.fill(x0, y0, x0 + 6, y0 + 1, 0xFF000000 | a);
                ctx.fill(x0, y0, x0 + 1, y0 + 6, 0xFF000000 | a);
                ctx.fill(x1 - 6, y1 - 1, x1, y1, 0xFF000000 | b);
                ctx.fill(x1 - 1, y1 - 6, x1, y1, 0xFF000000 | b);
            }
            default -> {
                ctx.fillGradient(x0, y0, x1, y1, 0xD0000000 | a, 0xD0000000 | (b >> 1 & 0x7F7F7F));
                ctx.fill(x0, y0, x0 + 2, y1, 0xFF000000 | b);
            }
        }
    }
}
