package com.mayanhvietnam.desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

/** Biểu đồ cột tự vẽ bằng Java2D (không cần thư viện ngoài). */
final class BarChart extends JPanel {
    record Bar(String label, long value) {}

    private List<Bar> bars = new ArrayList<>();

    BarChart() {
        setOpaque(false);
        setPreferredSize(new Dimension(520, 260));
    }

    void setBars(List<Bar> bars) {
        this.bars = bars;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int left = 70, right = 16, top = 24, bottom = 34;
        int width = getWidth() - left - right;
        int height = getHeight() - top - bottom;
        if (width <= 0 || height <= 0) { g.dispose(); return; }

        long max = 1;
        for (Bar bar : bars) max = Math.max(max, bar.value());
        long step = niceStep(max / 4.0);
        long axisMax = Math.max(step * 4, step);

        g.setFont(getFont().deriveFont(11f));
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i <= 4; i++) {
            long value = step * i;
            int y = top + height - (int) (height * (double) value / axisMax);
            g.setColor(new Color(236, 239, 242));
            g.setStroke(new BasicStroke(1f));
            g.drawLine(left, y, left + width, y);
            g.setColor(Ui.MUTED);
            String text = shortMoney(value);
            g.drawString(text, left - 8 - fm.stringWidth(text), y + fm.getAscent() / 2 - 1);
        }

        if (bars.isEmpty()) {
            g.setColor(Ui.MUTED);
            g.drawString("Chưa có dữ liệu", left + width / 2 - 40, top + height / 2);
            g.dispose();
            return;
        }
        int slot = width / bars.size();
        int barWidth = Math.max(10, Math.min(56, (int) (slot * 0.55)));
        for (int i = 0; i < bars.size(); i++) {
            Bar bar = bars.get(i);
            int x = left + i * slot + (slot - barWidth) / 2;
            int barHeight = bar.value() == 0 ? 0 : Math.max(2, (int) (height * (double) bar.value() / axisMax));
            int y = top + height - barHeight;
            if (barHeight > 0) {
                Color topColor = i == bars.size() - 1 ? Ui.ORANGE : new Color(242, 138, 102);
                Color bottomColor = i == bars.size() - 1 ? new Color(245, 130, 86) : new Color(250, 184, 158);
                g.setPaint(new java.awt.GradientPaint(x, y, topColor, x, y + barHeight, bottomColor));
                g.fillRoundRect(x, y, barWidth, barHeight, 10, 10);
            }
            g.setColor(Ui.INK);
            g.setFont(getFont().deriveFont(Font.BOLD, 11f));
            fm = g.getFontMetrics();
            if (bar.value() > 0) {
                String value = shortMoney(bar.value());
                g.drawString(value, x + barWidth / 2 - fm.stringWidth(value) / 2, y - 5);
            }
            g.setFont(getFont().deriveFont(11f));
            fm = g.getFontMetrics();
            g.setColor(Ui.MUTED);
            g.drawString(bar.label(), x + barWidth / 2 - fm.stringWidth(bar.label()) / 2, top + height + 18);
        }
        g.dispose();
    }

    private static long niceStep(double raw) {
        if (raw <= 0) return 1;
        double magnitude = Math.pow(10, Math.floor(Math.log10(raw)));
        double residual = raw / magnitude;
        double nice = residual <= 1 ? 1 : residual <= 2 ? 2 : residual <= 5 ? 5 : 10;
        return Math.max(1, (long) (nice * magnitude));
    }

    /** Rút gọn số tiền: 12.500.000 → 12,5 tr; 1.200.000.000 → 1,2 tỷ. */
    static String shortMoney(long value) {
        if (value >= 1_000_000_000L) return trim(value / 1_000_000_000.0) + " tỷ";
        if (value >= 1_000_000L) return trim(value / 1_000_000.0) + " tr";
        if (value >= 1_000L) return trim(value / 1_000.0) + " k";
        return Long.toString(value);
    }

    private static String trim(double value) {
        String text = String.format(java.util.Locale.forLanguageTag("vi-VN"), "%.1f", value);
        return text.endsWith(",0") ? text.substring(0, text.length() - 2) : text;
    }
}
