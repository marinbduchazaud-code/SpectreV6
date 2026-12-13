package dev.spectre;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Big pixel-font "SPECTRE" logo drawn on the main menu. */
public final class TitleLogo {
    private static final String[][] LETTERS = {
            {".####", "#....", "#....", ".###.", "....#", "....#", "####."},   // S
            {"####.", "#...#", "#...#", "####.", "#....", "#....", "#...."},   // P
            {"#####", "#....", "#....", "####.", "#....", "#....", "#####"},   // E
            {".####", "#....", "#....", "#....", "#....", "#....", ".####"},   // C
            {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."},   // T
            {"####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"},   // R
            {"#####", "#....", "#....", "####.", "#....", "#....", "#####"},   // E
    };
    private static final int PIXEL = 4;
    private static final int X = 12;
    private static final int Y = 12;

    private TitleLogo() {}

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        long t = System.currentTimeMillis() / 12;
        int cx = X;
        for (int li = 0; li < LETTERS.length; li++) {
            String[] rows = LETTERS[li];
            for (int r = 0; r < rows.length; r++) {
                for (int c = 0; c < rows[r].length(); c++) {
                    if (rows[r].charAt(c) != '#') continue;
                    int px = cx + c * PIXEL;
                    int py = Y + r * PIXEL;
                    float hue = ((t + (li * 5 + c) * 7L) % 360) / 360f;
                    int color = 0xFF000000 | Mth.hsvToRgb(hue, 0.6f, 1f);
                    g.fill(px + 1, py + 1, px + PIXEL + 1, py + PIXEL + 1, 0x80000000); // shadow
                    g.fill(px, py, px + PIXEL, py + PIXEL, color);
                }
            }
            cx += 6 * PIXEL;
        }
        g.drawString(mc.font, "Client 1.0.0  -  Right Shift in game for the menu",
                X, Y + 7 * PIXEL + 6, 0xFFAAAAAA, true);
    }
}
