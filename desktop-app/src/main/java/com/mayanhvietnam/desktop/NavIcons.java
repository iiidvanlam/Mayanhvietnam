package com.mayanhvietnam.desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import javax.swing.Icon;

/** Biểu tượng vector vẽ bằng Java2D (nét mảnh sắc nét, tự lấy màu chữ hiện tại, không bị lỗi ô vuông font). */
final class NavIcons {
    enum Kind {
        HOME, DASHBOARD, SHOP, CART, POS, ORDERS, USERS, PROFILE, CAMERA, CATEGORY, BRAND, BRANCH, COMPARE, PLAY, BOLT
    }

    private NavIcons() {}

    static Icon of(Kind kind) { return of(kind, 16, null); }

    static Icon of(Kind kind, int size, Color fixedColor) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }

            @Override
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.translate(x, y);
                double scale = size / 16.0;
                g.scale(scale, scale);
                g.setColor(fixedColor != null ? fixedColor : c.getForeground());
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                draw(g, kind);
                g.dispose();
            }
        };
    }

    private static void draw(Graphics2D g, Kind kind) {
        switch (kind) {
            case HOME -> {
                g.drawPolyline(new int[]{2, 8, 14}, new int[]{7, 2, 7}, 3);
                g.drawPolyline(new int[]{4, 4, 12, 12}, new int[]{7, 14, 14, 7}, 4);
                g.drawRect(6, 10, 4, 4);
            }
            case DASHBOARD -> {
                g.drawRoundRect(2, 2, 5, 5, 2, 2);
                g.drawRoundRect(9, 2, 5, 5, 2, 2);
                g.drawRoundRect(2, 9, 5, 5, 2, 2);
                g.drawRoundRect(9, 9, 5, 5, 2, 2);
            }
            case SHOP -> {
                g.drawRoundRect(2, 5, 12, 9, 2, 2);
                g.drawArc(5, 2, 6, 6, 0, 180);
            }
            case CART -> {
                g.drawPolyline(new int[]{1, 3, 5, 13, 14, 4}, new int[]{3, 3, 10, 10, 5, 5}, 6);
                g.fillOval(5, 12, 2, 2);
                g.fillOval(11, 12, 2, 2);
            }
            case POS -> {
                g.drawRoundRect(2, 3, 12, 10, 2, 2);
                g.drawLine(2, 7, 14, 7);
                g.drawLine(5, 10, 8, 10);
            }
            case ORDERS -> {
                g.drawRoundRect(3, 2, 10, 12, 2, 2);
                g.drawLine(5, 6, 11, 6);
                g.drawLine(5, 9, 11, 9);
                g.drawLine(5, 12, 9, 12);
            }
            case USERS, PROFILE -> {
                g.drawOval(5, 2, 6, 6);
                g.drawArc(2, 9, 12, 8, 0, 180);
            }
            case CAMERA -> {
                g.drawRoundRect(2, 4, 12, 9, 2, 2);
                g.drawLine(5, 4, 6, 2);
                g.drawLine(6, 2, 10, 2);
                g.drawLine(10, 2, 11, 4);
                g.drawOval(6, 6, 4, 4);
            }
            case CATEGORY -> {
                g.drawLine(3, 4, 13, 4);
                g.drawLine(3, 8, 13, 8);
                g.drawLine(3, 12, 10, 12);
            }
            case BRAND -> {
                Polygon p = new Polygon(new int[]{8, 14, 8, 2}, new int[]{2, 8, 14, 8}, 4);
                g.drawPolygon(p);
            }
            case BRANCH -> {
                g.drawOval(4, 2, 8, 8);
                g.drawLine(5, 9, 8, 14);
                g.drawLine(11, 9, 8, 14);
                g.fillOval(7, 5, 2, 2);
            }
            case COMPARE -> {
                g.drawLine(3, 5, 13, 5);
                g.drawPolyline(new int[]{10, 13, 10}, new int[]{2, 5, 8}, 3);
                g.drawLine(13, 11, 3, 11);
                g.drawPolyline(new int[]{6, 3, 6}, new int[]{8, 11, 14}, 3);
            }
            case PLAY -> {
                Polygon tri = new Polygon(new int[]{4, 13, 4}, new int[]{3, 8, 13}, 3);
                g.fillPolygon(tri);
            }
            case BOLT -> {
                Polygon bolt = new Polygon(new int[]{9, 3, 8, 7, 13, 8}, new int[]{1, 9, 9, 15, 7, 7}, 6);
                g.fillPolygon(bolt);
            }
        }
    }
}
