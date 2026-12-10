package com.demo.dms;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.basic.BasicButtonUI;

final class CatalogTheme {
    static final Color INK = new Color(0x192F35);
    static final Color MUTED = new Color(0x52696E);
    static final Color TEAL = new Color(0x21675B);
    static final Color SURFACE = new Color(0xEEF4F2);
    static final Color RULE = new Color(0xD5E1DE);
    static final Color SELECTED = new Color(0xDCEDE7);
    static final Font BODY = new Font(Font.DIALOG, Font.PLAIN, 13);

    private CatalogTheme() {
    }

    static void install() {
        UIDefaults defaults = UIManager.getLookAndFeelDefaults();
        for (Object key : defaults.keySet().toArray()) {
            if (key instanceof String name && name.endsWith(".font")) {
                Font font = defaults.getFont(key);
                if (font != null) {
                    UIManager.put(key, new FontUIResource(BODY.deriveFont(font.getStyle(), font.getSize2D())));
                }
            }
        }
        UIManager.put("swing.boldMetal", false);
        UIManager.put("Button.disabledText", MUTED);
        UIManager.put("ToggleButton.disabledText", MUTED);
        UIManager.put("TextField.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xACBFBA), 1, true), new EmptyBorder(6, 9, 6, 9)));
        UIManager.put("TextField.selectionBackground", SELECTED);
        UIManager.put("TextArea.selectionBackground", SELECTED);
    }

    static void styleButton(AbstractButton button, Tone tone) {
        button.setUI(new CatalogButtonUI(tone));
        button.setFont(BODY.deriveFont(Font.BOLD));
        button.setForeground(tone == Tone.PRIMARY ? Color.WHITE : INK);
        button.setBorder(new EmptyBorder(8, 12, 8, 12));
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setOpaque(false);
        button.setRolloverEnabled(true);
    }

    enum Tone {
        PRIMARY, SECONDARY, TAB
    }

    private static final class CatalogButtonUI extends BasicButtonUI {
        private static final Color HOVER = new Color(0xEDF5F1);
        private static final Color ACCENT_HOVER = new Color(0x19574D);
        private static final Color BORDER = new Color(0xAEBFBA);
        private final Tone tone;

        CatalogButtonUI(Tone tone) {
            this.tone = tone;
        }

        @Override
        public void paint(Graphics graphics, JComponent component) {
            AbstractButton button = (AbstractButton) component;
            Graphics2D surface = (Graphics2D) graphics.create();
            try {
                surface.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int width = button.getWidth() - 2;
                int height = button.getHeight() - 2;
                surface.setColor(background(button));
                surface.fillRoundRect(1, 1, width, height, 9, 9);
                surface.setColor(tone == Tone.PRIMARY && button.isEnabled()
                        ? TEAL : button.isSelected() ? TEAL : BORDER);
                surface.drawRoundRect(1, 1, width, height, 9, 9);
                if (button.hasFocus()) {
                    surface.setColor(tone == Tone.PRIMARY ? Color.WHITE : TEAL);
                    surface.drawRoundRect(3, 3, width - 4, height - 4, 7, 7);
                }
            } finally {
                surface.dispose();
            }
            super.paint(graphics, component);
        }

        private Color background(AbstractButton button) {
            if (!button.isEnabled()) {
                return SURFACE;
            }
            boolean engaged = button.getModel().isRollover() || button.getModel().isPressed();
            if (tone == Tone.PRIMARY) {
                return engaged ? ACCENT_HOVER : TEAL;
            }
            if (button.isSelected()) {
                return SELECTED;
            }
            return engaged ? HOVER : Color.WHITE;
        }
    }
}
