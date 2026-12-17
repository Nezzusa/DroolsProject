package com.canwedate.ui;

import com.canwedate.resources.ResourceRepository;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class DialogView implements DialogGateway {

    private static final Color BG_CREAM = new Color(243, 238, 234);
    private static final Color CARD_WHITE = new Color(255, 255, 255);
    private static final Color ACCENT_PINK = new Color(230, 0, 126);
    private static final Color ACCENT_PINK_DISABLED = new Color(224, 165, 198);
    private static final Color TEXT_DARK = new Color(28, 28, 28);
    private static final Color TEXT_MUTED = new Color(95, 95, 95);
    private static final Color BORDER_LIGHT = new Color(220, 212, 206);

    private enum NavAction {
        NONE,
        NEXT,
        BACK,
        RESTART,
        EXIT
    }

    private final ResourceRepository resources;
    private final List<String> answerHistory = new ArrayList<>();
    private final List<JTextArea> activeWrappingAreas = new ArrayList<>();

    private Runnable haltCallback;
    private int replayIndex = 0;
    private String preselectedOption = null;
    private NavAction lastNavAction = NavAction.NONE;

    private JFrame frame;
    private JPanel contentPanel;

    public DialogView(ResourceRepository resources) {
        this.resources = resources;
        initFrame();
    }

    public void beginSession(Runnable haltCallback) {
        this.haltCallback = haltCallback;
        this.replayIndex = 0;
        this.lastNavAction = NavAction.NONE;
    }

    public boolean shouldContinueRunning() {
        return lastNavAction == NavAction.BACK || lastNavAction == NavAction.RESTART;
    }

    private void initFrame() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        Runnable buildUi = () -> {
            frame = new JFrame(resources.getUiText("app.title"));
            frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    System.exit(0);
                }
            });
            frame.setMinimumSize(new Dimension(720, 610));
            frame.setSize(800, 660);
            frame.setLocationRelativeTo(null);

            JPanel root = new JPanel(new BorderLayout(0, 14));
            root.setBackground(BG_CREAM);
            root.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));

            root.add(buildHeader(), BorderLayout.NORTH);

            contentPanel = new JPanel(new BorderLayout());
            contentPanel.setBackground(CARD_WHITE);
            contentPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_LIGHT, 1),
                BorderFactory.createEmptyBorder(20, 26, 18, 26)
            ));
            contentPanel.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    updateWrappingWidths();
                }
            });
            root.add(contentPanel, BorderLayout.CENTER);

            frame.setContentPane(root);
            frame.setVisible(true);
        };

        try {
            if (SwingUtilities.isEventDispatchThread()) {
                buildUi.run();
            } else {
                SwingUtilities.invokeAndWait(buildUi);
            }
        } catch (Exception e) {
            throw new RuntimeException("Nie zaladowalo GUI", e);
        }
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(BG_CREAM);

        String logoPath = resources.getUiText("app.logo");
        URL logoUrl = getClass().getResource(logoPath);
        if (logoUrl != null) {
            JLabel logoLabel = new JLabel(new ImageIcon(logoUrl));
            header.add(logoLabel, BorderLayout.WEST);
        }

        JPanel titleBox = new JPanel();
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.setBackground(BG_CREAM);

        JLabel title = new JLabel(resources.getUiText("app.title"));
        title.setFont(new Font("SansSerif", Font.BOLD, 28));
        title.setForeground(TEXT_DARK);

        JLabel subtitle = new JLabel(resources.getUiText("app.subtitle"));
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 13));
        subtitle.setForeground(TEXT_MUTED);

        titleBox.add(Box.createVerticalGlue());
        titleBox.add(title);
        titleBox.add(Box.createVerticalStrut(4));
        titleBox.add(subtitle);
        titleBox.add(Box.createVerticalGlue());

        header.add(titleBox, BorderLayout.CENTER);
        return header;
    }

    @Override
    public String askQuestion(String questionKey, List<String> optionKeys) {
        if (replayIndex < answerHistory.size()) {
            return answerHistory.get(replayIndex++);
        }

        boolean canGoBack = !answerHistory.isEmpty();
        String initialSelection = preselectedOption;
        preselectedOption = null;

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> selected = new AtomicReference<>("");
        AtomicReference<NavAction> action = new AtomicReference<>(NavAction.NEXT);

        SwingUtilities.invokeLater(() -> {
            contentPanel.removeAll();
            activeWrappingAreas.clear();

            int innerWidth = getInnerContentWidth();

            JTextArea questionArea = createWrappingText(
                resources.getQuestionText(questionKey),
                new Font("SansSerif", Font.BOLD, 18),
                TEXT_DARK
            );
            questionArea.putClientProperty("widthOffset", 0);
            questionArea.setSize(new Dimension(innerWidth, Short.MAX_VALUE));
            activeWrappingAreas.add(questionArea);

            JPanel questionWrapper = new JPanel(new BorderLayout());
            questionWrapper.setBackground(CARD_WHITE);
            questionWrapper.setBorder(BorderFactory.createEmptyBorder(0, 0, 14, 0));
            questionWrapper.add(questionArea, BorderLayout.CENTER);
            contentPanel.add(questionWrapper, BorderLayout.NORTH);

            JPanel optionsList = new JPanel(new GridBagLayout());
            optionsList.setBackground(CARD_WHITE);

            ButtonGroup group = new ButtonGroup();
            JButton nextButton = createPrimaryButton(resources.getUiText("btn.next"));
            nextButton.setEnabled(false);

            boolean autoSelectSingle = optionKeys.size() == 1;

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.weightx = 1.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.insets = new Insets(3, 0, 3, 0);

            int rowIdx = 0;
            for (String optionKey : optionKeys) {
                gbc.gridy = rowIdx++;
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setBackground(CARD_WHITE);

                JRadioButton rb = new JRadioButton();
                rb.setActionCommand(optionKey);
                rb.setBackground(CARD_WHITE);
                rb.setFocusPainted(false);
                rb.setVerticalAlignment(SwingConstants.TOP);
                rb.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
                rb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                rb.addActionListener(e -> nextButton.setEnabled(true));
                group.add(rb);

                JTextArea optionText = createWrappingText(
                    resources.getOptionText(optionKey),
                    new Font("SansSerif", Font.PLAIN, 14),
                    TEXT_DARK
                );
                optionText.putClientProperty("widthOffset", 34);
                optionText.setSize(new Dimension(Math.max(200, innerWidth - 34), Short.MAX_VALUE));
                optionText.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                optionText.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        rb.doClick();
                    }
                });
                activeWrappingAreas.add(optionText);

                if (autoSelectSingle || optionKey.equals(initialSelection)) {
                    rb.setSelected(true);
                    nextButton.setEnabled(true);
                }

                row.add(rb, BorderLayout.WEST);
                row.add(optionText, BorderLayout.CENTER);
                optionsList.add(row, gbc);
            }

            gbc.gridy = rowIdx;
            gbc.weighty = 1.0;
            gbc.fill = GridBagConstraints.BOTH;
            JPanel filler = new JPanel();
            filler.setBackground(CARD_WHITE);
            optionsList.add(filler, gbc);

            contentPanel.add(optionsList, BorderLayout.CENTER);

            JPanel footer = new JPanel(new BorderLayout());
            footer.setBackground(CARD_WHITE);
            footer.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));

            JButton backButton = createSecondaryButton(resources.getUiText("btn.back"));
            backButton.setEnabled(canGoBack);
            backButton.addActionListener(e -> {
                action.set(NavAction.BACK);
                latch.countDown();
            });
            footer.add(backButton, BorderLayout.WEST);

            nextButton.addActionListener(e -> {
                if (group.getSelection() != null) {
                    selected.set(group.getSelection().getActionCommand());
                    action.set(NavAction.NEXT);
                    latch.countDown();
                }
            });
            footer.add(nextButton, BorderLayout.EAST);

            contentPanel.add(footer, BorderLayout.SOUTH);
            contentPanel.revalidate();
            contentPanel.repaint();
            SwingUtilities.invokeLater(this::updateWrappingWidths);
        });

        awaitQuietly(latch);

        if (action.get() == NavAction.BACK) {
            if (!answerHistory.isEmpty()) {
                preselectedOption = answerHistory.remove(answerHistory.size() - 1);
            }
            lastNavAction = NavAction.BACK;
            if (haltCallback != null) {
                haltCallback.run();
            }
            return "";
        }

        String chosen = selected.get();
        answerHistory.add(chosen);
        replayIndex++;
        return chosen;
    }

    @Override
    public void showVerdict(String verdictKey) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<NavAction> action = new AtomicReference<>(NavAction.EXIT);
        boolean canGoBack = !answerHistory.isEmpty();

        SwingUtilities.invokeLater(() -> {
            contentPanel.removeAll();
            activeWrappingAreas.clear();

            JLabel headerLabel = new JLabel(resources.getUiText("verdict.header"), SwingConstants.CENTER);
            headerLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
            headerLabel.setForeground(TEXT_MUTED);
            headerLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
            contentPanel.add(headerLabel, BorderLayout.NORTH);

            JPanel centerWrapper = new JPanel(new BorderLayout(0, 10));
            centerWrapper.setBackground(CARD_WHITE);

            BufferedImage verdictImg = loadImage(resources.getVerdictImagePath(verdictKey));
            if (verdictImg != null) {
                centerWrapper.add(new ScaledImagePanel(verdictImg), BorderLayout.CENTER);
            }

            JTextArea captionArea = createWrappingText(
                resources.getVerdictText(verdictKey),
                new Font("SansSerif", Font.PLAIN, 13),
                TEXT_MUTED
            );
            captionArea.putClientProperty("widthOffset", 0);
            captionArea.setSize(new Dimension(getInnerContentWidth(), Short.MAX_VALUE));
            activeWrappingAreas.add(captionArea);
            centerWrapper.add(captionArea, BorderLayout.SOUTH);

            contentPanel.add(centerWrapper, BorderLayout.CENTER);

            JPanel footer = new JPanel(new BorderLayout());
            footer.setBackground(CARD_WHITE);
            footer.setBorder(BorderFactory.createEmptyBorder(14, 0, 0, 0));

            JButton backButton = createSecondaryButton(resources.getUiText("btn.back"));
            backButton.setEnabled(canGoBack);
            backButton.addActionListener(e -> {
                action.set(NavAction.BACK);
                latch.countDown();
            });
            footer.add(backButton, BorderLayout.WEST);

            JPanel rightButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            rightButtons.setBackground(CARD_WHITE);

            JButton exitButton = createSecondaryButton(resources.getUiText("btn.exit"));
            exitButton.addActionListener(e -> {
                action.set(NavAction.EXIT);
                frame.dispose();
                latch.countDown();
            });

            JButton restartButton = createPrimaryButton(resources.getUiText("btn.restart"));
            restartButton.addActionListener(e -> {
                action.set(NavAction.RESTART);
                latch.countDown();
            });

            rightButtons.add(exitButton);
            rightButtons.add(restartButton);
            footer.add(rightButtons, BorderLayout.EAST);

            contentPanel.add(footer, BorderLayout.SOUTH);
            contentPanel.revalidate();
            contentPanel.repaint();
            SwingUtilities.invokeLater(this::updateWrappingWidths);
        });

        awaitQuietly(latch);

        lastNavAction = action.get();
        if (lastNavAction == NavAction.BACK && !answerHistory.isEmpty()) {
            preselectedOption = answerHistory.remove(answerHistory.size() - 1);
        } else if (lastNavAction == NavAction.RESTART) {
            answerHistory.clear();
            preselectedOption = null;
        }
    }

    private int getInnerContentWidth() {
        int w = contentPanel.getWidth();
        Insets insets = contentPanel.getInsets();
        if (w <= 0) {
            w = 720;
        }
        return Math.max(260, w - insets.left - insets.right - 8);
    }

    private void updateWrappingWidths() {
        int innerWidth = getInnerContentWidth();
        for (JTextArea area : activeWrappingAreas) {
            Object offsetObj = area.getClientProperty("widthOffset");
            int offset = offsetObj instanceof Integer ? (Integer) offsetObj : 0;
            area.setSize(new Dimension(Math.max(180, innerWidth - offset), Short.MAX_VALUE));
        }
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    private JTextArea createWrappingText(String text, Font font, Color color) {
        JTextArea area = new JTextArea(text);
        area.setFont(font);
        area.setForeground(color);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setOpaque(false);
        area.setFocusable(false);
        area.setBorder(null);
        return area;
    }

    private BufferedImage loadImage(String resourcePath) {
        if (resourcePath == null) {
            return null;
        }
        URL imgUrl = getClass().getResource(resourcePath);
        if (imgUrl == null) {
            return null;
        }
        try {
            return ImageIO.read(imgUrl);
        } catch (IOException e) {
            return null;
        }
    }

    private JButton createPrimaryButton(String text) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(isEnabled() ? ACCENT_PINK : ACCENT_PINK_DISABLED);
                g.fillRect(0, 0, getWidth(), getHeight());
                super.paintComponent(g);
            }
        };
        button.setFont(new Font("SansSerif", Font.BOLD, 14));
        button.setForeground(Color.WHITE);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createEmptyBorder(9, 22, 9, 22));
        return button;
    }

    private JButton createSecondaryButton(String text) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(isEnabled() ? BG_CREAM : CARD_WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                super.paintComponent(g);
            }
        };
        button.setFont(new Font("SansSerif", Font.PLAIN, 14));
        button.setForeground(TEXT_DARK);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(BORDER_LIGHT, 1),
            BorderFactory.createEmptyBorder(8, 18, 8, 18)
        ));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static class ScaledImagePanel extends JPanel {
        private final BufferedImage image;

        ScaledImagePanel(BufferedImage image) {
            this.image = image;
            setBackground(CARD_WHITE);
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (image == null) {
                return;
            }
            int availW = Math.max(1, getWidth() - 16);
            int availH = Math.max(1, getHeight() - 16);
            double scaleX = (double) availW / image.getWidth();
            double scaleY = (double) availH / image.getHeight();
            double scale = Math.min(Math.min(scaleX, scaleY), 1.5);

            int drawW = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int drawH = Math.max(1, (int) Math.round(image.getHeight() * scale));
            int x = (getWidth() - drawW) / 2;
            int y = (getHeight() - drawH) / 2;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.drawImage(image, x, y, drawW, drawH, null);
            g2.dispose();
        }
    }
}
