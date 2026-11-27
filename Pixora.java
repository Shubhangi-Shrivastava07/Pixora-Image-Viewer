
package pixora;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public class Pixora extends JFrame {

    private static final Color BG = new Color(14, 18, 30);
    private static final Color SIDEBAR = new Color(20, 26, 42);
    private static final Color PANEL = new Color(25, 33, 53);
    private static final Color ACCENT = new Color(93, 116, 255);
    private static final Color TEXT = new Color(239, 243, 255);
    private static final Color MUTED = new Color(151, 164, 190);
    private static final Color BORDER = new Color(48, 60, 88);

    private final List<File> allImages = new ArrayList<>();
    private final List<File> visibleImages = new ArrayList<>();
    private final Set<String> favorites = new LinkedHashSet<>();
    private final DefaultListModel<File> thumbnailModel =
            new DefaultListModel<>();

    private final Path favoritesFile = Paths.get(
            System.getProperty("user.home"),
            ".pixora", "favorites.txt");

    private JPanel headerPanel, sidebarPanel, toolbarPanel;
    private JPanel statusPanel, mainPanel, galleryHeader;
    private JPanel contentPanel;

    private JScrollPane imageScroll;
    private JList<File> thumbnailList;
    private JTextField searchField;

    private JLabel titleLabel, subtitleLabel;
    private JLabel imageCountLabel, statusLabel;
    private JLabel fileInfoLabel, favoriteCountLabel;

    private JButton favoriteButton, slideshowButton;

    private ImageCanvas imageCanvas;

    private BufferedImage currentImage;
    private File currentFolder;

    private int currentIndex = -1;
    private int rotation = 0;

    private double zoom = 1.0;

    private boolean favoritesOnly = false;
    private boolean fullScreen = false;
    private boolean slideshowPlaying = false;
    private boolean fitToWindow = true;

    private javax.swing.Timer slideshowTimer;

    private GraphicsDevice graphicsDevice;
    private int previousExtendedState = JFrame.NORMAL;

    public Pixora() {
        super("Pixora | Desktop Image Studio");

        loadFavorites();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1050, 680));
        setSize(1380, 850);
        setLocationRelativeTo(null);
        setBackground(BG);
        setIconImage(createAppIcon());

        graphicsDevice = GraphicsEnvironment
                .getLocalGraphicsEnvironment()
                .getDefaultScreenDevice();

        buildInterface();
        installKeyboardShortcuts();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopSlideshow();
                saveFavorites();

                if (graphicsDevice.getFullScreenWindow()
                        == Pixora.this) {
                    graphicsDevice.setFullScreenWindow(null);
                }
            }
        });
    }

    // ================= MAIN INTERFACE =================

    private void buildInterface() {

        getContentPane().setBackground(BG);
        setLayout(new BorderLayout());

        headerPanel = buildHeader();
        add(headerPanel, BorderLayout.NORTH);

        sidebarPanel = buildSidebar();
        add(sidebarPanel, BorderLayout.WEST);

        mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(BG);

        galleryHeader = buildGalleryHeader();
        mainPanel.add(galleryHeader, BorderLayout.NORTH);

        contentPanel = new JPanel(new BorderLayout());
        contentPanel.setBackground(BG);

        imageCanvas = new ImageCanvas();

        imageScroll = new JScrollPane(imageCanvas);
        imageScroll.setBorder(BorderFactory.createEmptyBorder());
        imageScroll.getViewport().setBackground(
                new Color(10, 14, 24));

        imageScroll.getVerticalScrollBar().setUnitIncrement(24);
        imageScroll.getHorizontalScrollBar().setUnitIncrement(24);

        styleScrollBar(imageScroll.getVerticalScrollBar());
        styleScrollBar(imageScroll.getHorizontalScrollBar());

        contentPanel.add(imageScroll, BorderLayout.CENTER);

        mainPanel.add(contentPanel, BorderLayout.CENTER);

        toolbarPanel = buildToolbar();
        mainPanel.add(toolbarPanel, BorderLayout.SOUTH);

        add(mainPanel, BorderLayout.CENTER);

        statusPanel = buildStatusBar();
        add(statusPanel, BorderLayout.SOUTH);

        showWelcomeScreen();
        updateCounts();
    }

    // ================= HEADER =================

    private JPanel buildHeader() {

        JPanel header = new JPanel(new BorderLayout());

        header.setBackground(SIDEBAR);
        header.setBorder(new MatteBorder(
                0, 0, 1, 0, BORDER));

        header.setPreferredSize(new Dimension(100, 76));

        JPanel brand = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 16, 12));

        brand.setOpaque(false);

        JLabel logo = new JLabel("P", SwingConstants.CENTER);

        logo.setFont(new Font("Segoe UI", Font.BOLD, 25));
        logo.setForeground(Color.WHITE);
        logo.setOpaque(true);
        logo.setBackground(ACCENT);
        logo.setPreferredSize(new Dimension(44, 44));

        logo.setBorder(new LineBorder(
                new Color(130, 146, 255), 1, true));

        JPanel brandText = new JPanel();

        brandText.setOpaque(false);
        brandText.setLayout(new BoxLayout(
                brandText, BoxLayout.Y_AXIS));

        JLabel name = new JLabel("PIXORA");
        name.setFont(new Font("Segoe UI", Font.BOLD, 21));
        name.setForeground(TEXT);

        JLabel tagline = new JLabel(
                "YOUR PERSONAL IMAGE STUDIO");

        tagline.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        tagline.setForeground(MUTED);

        brandText.add(name);
        brandText.add(tagline);

        brand.add(logo);
        brand.add(brandText);

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 12, 17));

        actions.setOpaque(false);

        JButton open = primaryButton("+  Open Folder");
        open.addActionListener(e -> chooseFolder());

        JButton full = ghostButton("Full Screen");
        full.addActionListener(e -> toggleFullScreen());

        actions.add(open);
        actions.add(full);

        header.add(brand, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        return header;
    }

    // ================= SIDEBAR =================

    private JPanel buildSidebar() {

        JPanel side = new JPanel(new BorderLayout(0, 12));

        side.setBackground(SIDEBAR);
        side.setPreferredSize(new Dimension(285, 100));

        side.setBorder(new EmptyBorder(20, 16, 16, 16));

        JLabel section = new JLabel("LIBRARY");

        section.setFont(new Font("Segoe UI", Font.BOLD, 11));
        section.setForeground(MUTED);

        JPanel nav = new JPanel();

        nav.setOpaque(false);
        nav.setLayout(new BoxLayout(
                nav, BoxLayout.Y_AXIS));

        JButton allButton = sidebarButton("▦", "All Photos");
        JButton favButton = sidebarButton("♡", "Favorites");
        JButton openButton = sidebarButton("▣", "Open Folder");

        allButton.addActionListener(e -> {
            favoritesOnly = false;
            searchField.setText("");
            applyFilter();
        });

        favButton.addActionListener(e -> {
            favoritesOnly = true;
            applyFilter();
        });

        openButton.addActionListener(e -> chooseFolder());

        nav.add(section);
        nav.add(Box.createVerticalStrut(14));
        nav.add(allButton);
        nav.add(Box.createVerticalStrut(5));
        nav.add(favButton);
        nav.add(Box.createVerticalStrut(5));
        nav.add(openButton);
        nav.add(Box.createVerticalStrut(24));

        JLabel galleryTitle = new JLabel("YOUR PHOTOS");

        galleryTitle.setFont(new Font("Segoe UI", Font.BOLD, 11));
        galleryTitle.setForeground(MUTED);

        JPanel galleryTop = new JPanel(new BorderLayout());
        galleryTop.setOpaque(false);

        galleryTop.add(galleryTitle, BorderLayout.WEST);

        imageCountLabel = new JLabel("0");
        imageCountLabel.setForeground(MUTED);

        galleryTop.add(imageCountLabel, BorderLayout.EAST);

        thumbnailList = new JList<>(thumbnailModel);

        thumbnailList.setBackground(SIDEBAR);
        thumbnailList.setForeground(TEXT);

        thumbnailList.setSelectionBackground(
                new Color(49, 64, 105));

        thumbnailList.setSelectionForeground(Color.WHITE);
        thumbnailList.setFixedCellHeight(76);

        thumbnailList.setCellRenderer(new PhotoCellRenderer());
        thumbnailList.setBorder(new EmptyBorder(5, 0, 5, 0));

        thumbnailList.addListSelectionListener(e -> {

            if (!e.getValueIsAdjusting()) {

                int selected = thumbnailList.getSelectedIndex();

                if (selected >= 0
                        && selected < visibleImages.size()) {
                    showImage(selected);
                }
            }
        });

        JScrollPane listScroll = new JScrollPane(thumbnailList);

        listScroll.setBorder(BorderFactory.createEmptyBorder());
        listScroll.getViewport().setBackground(SIDEBAR);

        styleScrollBar(listScroll.getVerticalScrollBar());

        JPanel gallery = new JPanel(new BorderLayout(0, 8));
        gallery.setOpaque(false);

        gallery.add(galleryTop, BorderLayout.NORTH);
        gallery.add(listScroll, BorderLayout.CENTER);

        nav.add(gallery);

        side.add(nav, BorderLayout.CENTER);

        JPanel bottom = new JPanel();

        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(
                bottom, BoxLayout.Y_AXIS));

        favoriteCountLabel = new JLabel(
                "♡  0 saved favorites");

        favoriteCountLabel.setForeground(MUTED);
        favoriteCountLabel.setFont(
                new Font("Segoe UI", Font.PLAIN, 11));

        JLabel tip = new JLabel(
                "<html><div style='width:210px'>"
                + "Tip: Use left and right arrows to browse photos. "
                + "Press Space to play slideshow.</div></html>");

        tip.setForeground(MUTED);
        tip.setFont(new Font("Segoe UI", Font.PLAIN, 10));

        tip.setBorder(new EmptyBorder(12, 0, 0, 0));

        bottom.add(new JSeparator());
        bottom.add(Box.createVerticalStrut(12));
        bottom.add(favoriteCountLabel);
        bottom.add(tip);

        side.add(bottom, BorderLayout.SOUTH);

        return side;
    }

    // ================= GALLERY HEADER =================

    private JPanel buildGalleryHeader() {

        JPanel panel = new JPanel(new BorderLayout(15, 0));

        panel.setBackground(BG);
        panel.setBorder(new EmptyBorder(20, 24, 16, 24));

        JPanel labels = new JPanel();

        labels.setOpaque(false);
        labels.setLayout(new BoxLayout(
                labels, BoxLayout.Y_AXIS));

        titleLabel = new JLabel("Your Gallery");

        titleLabel.setFont(
                new Font("Segoe UI", Font.BOLD, 22));

        titleLabel.setForeground(TEXT);

        subtitleLabel = new JLabel(
                "Choose a folder to start exploring your photos");

        subtitleLabel.setFont(
                new Font("Segoe UI", Font.PLAIN, 12));

        subtitleLabel.setForeground(MUTED);

        labels.add(titleLabel);
        labels.add(Box.createVerticalStrut(4));
        labels.add(subtitleLabel);

        JPanel searchPanel = new JPanel(
                new BorderLayout(8, 0));

        searchPanel.setBackground(PANEL);

        searchPanel.setBorder(new CompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(5, 10, 5, 10)));

        searchPanel.setPreferredSize(new Dimension(270, 40));

        JLabel searchIcon = new JLabel("Search");

        searchIcon.setFont(
                new Font("Segoe UI", Font.BOLD, 11));

        searchIcon.setForeground(MUTED);

        searchField = new JTextField();

        searchField.setOpaque(false);
        searchField.setForeground(TEXT);
        searchField.setCaretColor(Color.WHITE);

        searchField.setFont(
                new Font("Segoe UI", Font.PLAIN, 12));

        searchField.setBorder(BorderFactory.createEmptyBorder());
        searchField.setToolTipText("Search images by filename");

        searchField.getDocument().addDocumentListener(
                new DocumentListener() {

            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });

        searchPanel.add(searchIcon, BorderLayout.WEST);
        searchPanel.add(searchField, BorderLayout.CENTER);

        panel.add(labels, BorderLayout.WEST);
        panel.add(searchPanel, BorderLayout.EAST);

        return panel;
    }

    // ================= TOOLBAR =================

    private JPanel buildToolbar() {

        JPanel bar = new JPanel(new BorderLayout());

        bar.setBackground(SIDEBAR);

        bar.setBorder(new CompoundBorder(
                new MatteBorder(1, 0, 0, 0, BORDER),
                new EmptyBorder(12, 18, 12, 18)));

        JPanel left = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 7, 0));

        left.setOpaque(false);

        JButton previous = toolButton("Previous", "Previous image");
        JButton next = toolButton("Next", "Next image");

        JButton zoomOut = toolButton("-", "Zoom out");
        JButton zoomIn = toolButton("+", "Zoom in");

        JButton rotate = toolButton("Rotate", "Rotate image");
        JButton fit = toolButton("Fit", "Fit image to window");
        JButton actual = toolButton("1:1", "Actual size");

        previous.addActionListener(e -> moveImage(-1));
        next.addActionListener(e -> moveImage(1));

        zoomOut.addActionListener(e -> changeZoom(-0.2));
        zoomIn.addActionListener(e -> changeZoom(0.2));

        rotate.addActionListener(e -> {
            rotation = (rotation + 90) % 360;
            imageCanvas.repaint();
        });

        fit.addActionListener(e -> {
            fitToWindow = true;
            zoom = 1.0;
            imageCanvas.repaint();
        });

        actual.addActionListener(e -> {
            fitToWindow = false;
            zoom = 1.0;
            imageCanvas.repaint();
        });

        left.add(previous);
        left.add(next);
        left.add(Box.createHorizontalStrut(12));
        left.add(zoomOut);
        left.add(zoomIn);
        left.add(rotate);
        left.add(fit);
        left.add(actual);

        JPanel right = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0));

        right.setOpaque(false);

        favoriteButton = toolButton(
                "Favorite", "Add or remove favorite");

        favoriteButton.addActionListener(e -> toggleFavorite());

        slideshowButton = primaryButton("Play Slideshow");

        slideshowButton.addActionListener(
                e -> toggleSlideshow());

        right.add(favoriteButton);
        right.add(slideshowButton);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);

        return bar;
    }

    // ================= STATUS BAR =================

    private JPanel buildStatusBar() {

        JPanel status = new JPanel(new BorderLayout());

        status.setBackground(new Color(12, 16, 27));

        status.setBorder(new EmptyBorder(7, 18, 7, 18));

        statusLabel = new JLabel(
                "Ready - Open a folder to begin");

        statusLabel.setForeground(MUTED);

        statusLabel.setFont(
                new Font("Segoe UI", Font.PLAIN, 10));

        fileInfoLabel = new JLabel("No image selected");

        fileInfoLabel.setForeground(MUTED);

        fileInfoLabel.setFont(
                new Font("Segoe UI", Font.PLAIN, 10));

        status.add(statusLabel, BorderLayout.WEST);
        status.add(fileInfoLabel, BorderLayout.EAST);

        return status;
    }

    // ================= BUTTON STYLES =================

    private JButton sidebarButton(String icon, String text) {

        JButton b = new JButton(icon + "    " + text);

        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        b.setForeground(new Color(225, 232, 255));
        b.setBackground(new Color(20, 26, 42));

        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);

        b.setBorder(new EmptyBorder(11, 12, 11, 12));

        b.setCursor(Cursor.getPredefinedCursor(
                Cursor.HAND_CURSOR));

        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);

        b.addMouseListener(new MouseAdapter() {

            public void mouseEntered(MouseEvent e) {
                b.setBackground(new Color(45, 58, 90));
            }

            public void mouseExited(MouseEvent e) {
                b.setBackground(new Color(20, 26, 42));
            }
        });

        return b;
    }

    private JButton primaryButton(String text) {

        JButton b = new JButton(text);

        b.setFont(new Font("Segoe UI", Font.BOLD, 13));
        b.setForeground(Color.WHITE);
        b.setBackground(new Color(83, 105, 245));

        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);

        b.setBorder(new EmptyBorder(11, 18, 11, 18));

        b.setCursor(Cursor.getPredefinedCursor(
                Cursor.HAND_CURSOR));

        b.addMouseListener(new MouseAdapter() {

            public void mouseEntered(MouseEvent e) {
                b.setBackground(new Color(110, 130, 255));
            }

            public void mouseExited(MouseEvent e) {
                b.setBackground(new Color(83, 105, 245));
            }
        });

        return b;
    }

    private JButton ghostButton(String text) {

        JButton b = toolButton(text, text);

        b.setBorder(new CompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(8, 12, 8, 12)));

        return b;
    }

    private JButton toolButton(String text, String tooltip) {

        JButton b = new JButton(text);

        b.setToolTipText(tooltip);

        b.setFont(new Font("Segoe UI", Font.BOLD, 12));

        b.setForeground(new Color(235, 240, 255));
        b.setBackground(new Color(42, 53, 80));

        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(true);
        b.setFocusPainted(false);

        b.setBorder(new CompoundBorder(
                new LineBorder(
                        new Color(65, 80, 115), 1, true),
                new EmptyBorder(9, 13, 9, 13)));

        b.setCursor(Cursor.getPredefinedCursor(
                Cursor.HAND_CURSOR));

        b.addMouseListener(new MouseAdapter() {

            public void mouseEntered(MouseEvent e) {
                b.setBackground(new Color(65, 83, 130));
            }

            public void mouseExited(MouseEvent e) {
                b.setBackground(new Color(42, 53, 80));
            }
        });

        return b;
    }

    private void styleScrollBar(JScrollBar bar) {
        bar.setBackground(SIDEBAR);
        bar.setForeground(ACCENT);
        bar.setPreferredSize(new Dimension(9, 9));
    }

    // ================= THUMBNAIL RENDERER =================

    private class PhotoCellRenderer extends JPanel
            implements ListCellRenderer<File> {

        private final JLabel thumbnail = new JLabel();
        private final JLabel name = new JLabel();
        private final JLabel details = new JLabel();

        PhotoCellRenderer() {

            setLayout(new BorderLayout(10, 0));
            setBorder(new EmptyBorder(7, 7, 7, 7));
            setOpaque(true);

            thumbnail.setPreferredSize(new Dimension(58, 58));

            thumbnail.setHorizontalAlignment(
                    JLabel.CENTER);

            JPanel text = new JPanel();

            text.setOpaque(false);

            text.setLayout(new BoxLayout(
                    text, BoxLayout.Y_AXIS));

            name.setFont(
                    new Font("Segoe UI", Font.BOLD, 11));

            name.setForeground(TEXT);

            details.setFont(
                    new Font("Segoe UI", Font.PLAIN, 9));

            details.setForeground(MUTED);

            text.add(Box.createVerticalGlue());
            text.add(name);
            text.add(Box.createVerticalStrut(5));
            text.add(details);
            text.add(Box.createVerticalGlue());

            add(thumbnail, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends File> list,
                File file, int index,
                boolean selected, boolean focus) {

            name.setText(file.getName());

            details.setText(
                    favorites.contains(file.getAbsolutePath())
                    ? "Favorite" : "IMAGE");

            setBackground(selected
                    ? new Color(49, 64, 105) : SIDEBAR);

            try {

                BufferedImage img = ImageIO.read(file);

                if (img != null) {

                    Image scaled = img.getScaledInstance(
                            58, 58, Image.SCALE_SMOOTH);

                    thumbnail.setIcon(new ImageIcon(scaled));
                    thumbnail.setText("");

                } else {

                    thumbnail.setIcon(null);
                    thumbnail.setText("IMG");
                    thumbnail.setForeground(MUTED);
                }

            } catch (IOException ex) {

                thumbnail.setIcon(null);
                thumbnail.setText("IMG");
                thumbnail.setForeground(MUTED);
            }

            return this;
        }
    }

    // ================= IMAGE DISPLAY PANEL =================

    private class ImageCanvas extends JPanel {

        ImageCanvas() {
            setBackground(new Color(10, 14, 24));
            setOpaque(true);
            setPreferredSize(new Dimension(900, 600));
        }

        @Override
        protected void paintComponent(Graphics graphics) {

            super.paintComponent(graphics);

            Graphics2D g = (Graphics2D) graphics.create();

            g.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);

            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            if (currentImage == null) {
                drawEmptyState(g);
                g.dispose();
                return;
            }

            BufferedImage rotated =
                    rotateImage(currentImage, rotation);

            int availableW = Math.max(1, getWidth() - 60);
            int availableH = Math.max(1, getHeight() - 60);

            double scale = zoom;

            if (fitToWindow) {

                scale = Math.min(
                        (double) availableW / rotated.getWidth(),
                        (double) availableH / rotated.getHeight());

                scale = Math.min(scale, 1.0) * zoom;
            }

            int w = Math.max(1,
                    (int) (rotated.getWidth() * scale));

            int h = Math.max(1,
                    (int) (rotated.getHeight() * scale));

            int x = (getWidth() - w) / 2;
            int y = (getHeight() - h) / 2;

            g.setColor(new Color(0, 0, 0, 65));

            g.fillRoundRect(
                    x + 7, y + 9, w, h, 12, 12);

            g.drawImage(rotated, x, y, w, h, null);

            g.setColor(new Color(255, 255, 255, 35));

            g.drawRoundRect(x, y, w, h, 4, 4);

            g.dispose();
        }

        private void drawEmptyState(Graphics2D g) {

            int cx = getWidth() / 2;
            int cy = getHeight() / 2;

            g.setColor(new Color(31, 41, 65));

            g.fillRoundRect(
                    cx - 110, cy - 125,
                    220, 150, 24, 24);

            g.setColor(new Color(91, 112, 255));

            g.setStroke(new BasicStroke(4));

            g.drawRoundRect(
                    cx - 62, cy - 88,
                    124, 78, 12, 12);

            g.drawOval(cx - 20, cy - 68, 40, 40);
            g.fillOval(cx + 28, cy - 77, 10, 10);

            g.setFont(new Font("Segoe UI", Font.BOLD, 20));
            g.setColor(TEXT);

            String heading = "Your photos, beautifully organized";

            FontMetrics fm = g.getFontMetrics();

            g.drawString(
                    heading,
                    cx - fm.stringWidth(heading) / 2,
                    cy + 65);

            g.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            g.setColor(MUTED);

            String sub =
                    "Open a folder to start exploring your collection";

            fm = g.getFontMetrics();

            g.drawString(
                    sub,
                    cx - fm.stringWidth(sub) / 2,
                    cy + 92);
        }
    }

    // ================= FOLDER SELECTION =================

    private void chooseFolder() {

        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle(
                "Choose a folder containing photos");

        chooser.setFileSelectionMode(
                JFileChooser.DIRECTORIES_ONLY);

        if (chooser.showOpenDialog(this)
                != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File folder = chooser.getSelectedFile();
        File[] files = folder.listFiles();

        if (files == null) {
            showError("The selected folder cannot be read.");
            return;
        }

        stopSlideshow();

        allImages.clear();

        for (File file : files) {

            if (file.isFile() && isSupportedImage(file)) {
                allImages.add(file);
            }
        }

        allImages.sort(Comparator.comparing(
                File::getName,
                String.CASE_INSENSITIVE_ORDER));

        currentFolder = folder;
        favoritesOnly = false;

        searchField.setText("");

        applyFilter();

        titleLabel.setText(folder.getName());
        subtitleLabel.setText("Your photo collection");

        statusLabel.setText(
                "Folder loaded: " + folder.getAbsolutePath());

        if (allImages.isEmpty()) {

            showError(
                    "No supported images were found in this folder.\n"
                    + "Supported formats: JPG, JPEG, PNG, GIF, BMP, WBMP.");
        }
    }

    private boolean isSupportedImage(File file) {

        String n = file.getName().toLowerCase(Locale.ROOT);

        return n.endsWith(".jpg")
                || n.endsWith(".jpeg")
                || n.endsWith(".png")
                || n.endsWith(".gif")
                || n.endsWith(".bmp")
                || n.endsWith(".wbmp");
    }

    // ================= SEARCH AND FILTER =================

    private void applyFilter() {

        if (searchField == null || thumbnailList == null) {
            return;
        }

        String query = searchField.getText()
                .trim().toLowerCase(Locale.ROOT);

        File previouslySelected = null;

        if (currentIndex >= 0
                && currentIndex < visibleImages.size()) {

            previouslySelected =
                    visibleImages.get(currentIndex);
        }

        visibleImages.clear();
        thumbnailModel.clear();

        for (File file : allImages) {

            boolean nameMatches =
                    file.getName().toLowerCase(Locale.ROOT)
                    .contains(query);

            boolean favoriteMatches =
                    !favoritesOnly
                    || favorites.contains(file.getAbsolutePath());

            if (nameMatches && favoriteMatches) {

                visibleImages.add(file);
                thumbnailModel.addElement(file);
            }
        }

        updateCounts();

        if (visibleImages.isEmpty()) {

            currentImage = null;
            currentIndex = -1;

            imageCanvas.repaint();

            fileInfoLabel.setText("No image selected");
            statusLabel.setText("No matching images");

            return;
        }

        int index = previouslySelected == null
                ? 0 : visibleImages.indexOf(previouslySelected);

        if (index < 0) {
            index = 0;
        }

        thumbnailList.setSelectedIndex(index);
        thumbnailList.ensureIndexIsVisible(index);
    }

    // ================= DISPLAY IMAGE =================

    private void showImage(int index) {

        if (index < 0 || index >= visibleImages.size()) {
            return;
        }

        File file = visibleImages.get(index);

        try {

            BufferedImage loaded = ImageIO.read(file);

            if (loaded == null) {
                throw new IOException(
                        "Unsupported or damaged image.");
            }

            currentImage = loaded;
            currentIndex = index;

            rotation = 0;
            zoom = 1.0;
            fitToWindow = true;

            imageCanvas.revalidate();
            imageCanvas.repaint();

            titleLabel.setText(file.getName());

            subtitleLabel.setText(
                    "Photo " + (index + 1)
                    + " of " + visibleImages.size());

            statusLabel.setText("Ready");

            fileInfoLabel.setText(
                    loaded.getWidth() + " x "
                    + loaded.getHeight()
                    + " px     |     "
                    + readableSize(file.length()));

            updateFavoriteButton();
            updateCounts();

        } catch (IOException | RuntimeException ex) {

            currentImage = null;
            imageCanvas.repaint();

            statusLabel.setText(
                    "Unable to open " + file.getName());

            showError(
                    "Could not open this image:\n"
                    + file.getName()
                    + "\n\n" + ex.getMessage());
        }
    }

    // ================= FILE SIZE =================

    private String readableSize(long bytes) {

        if (bytes < 1024) {
            return bytes + " B";
        }

        if (bytes < 1024 * 1024) {

            return String.format(
                    Locale.US, "%.1f KB",
                    bytes / 1024.0);
        }

        return String.format(
                Locale.US, "%.1f MB",
                bytes / (1024.0 * 1024.0));
    }

    // ================= IMAGE ROTATION =================

    private BufferedImage rotateImage(
            BufferedImage source, int angle) {

        if (source == null || angle == 0) {
            return source;
        }

        int w = source.getWidth();
        int h = source.getHeight();

        int nw = (angle == 90 || angle == 270) ? h : w;
        int nh = (angle == 90 || angle == 270) ? w : h;

        BufferedImage result = new BufferedImage(
                nw, nh, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = result.createGraphics();

        AffineTransform tx = new AffineTransform();

        tx.translate(nw / 2.0, nh / 2.0);
        tx.rotate(Math.toRadians(angle));
        tx.translate(-w / 2.0, -h / 2.0);

        g.drawImage(source, tx, null);
        g.dispose();

        return result;
    }

    // ================= NEXT AND PREVIOUS =================

    private void moveImage(int direction) {

        if (visibleImages.isEmpty()) {
            return;
        }

        int next = currentIndex + direction;

        if (next >= visibleImages.size()) {
            next = 0;
        }

        if (next < 0) {
            next = visibleImages.size() - 1;
        }

        thumbnailList.setSelectedIndex(next);
        thumbnailList.ensureIndexIsVisible(next);
    }

    // ================= ZOOM =================

    private void changeZoom(double amount) {

        if (currentImage == null) {
            return;
        }

        fitToWindow = false;

        zoom = Math.max(
                0.2, Math.min(5.0, zoom + amount));

        imageCanvas.repaint();

        statusLabel.setText(
                "Zoom: " + Math.round(zoom * 100) + "%");
    }

    // ================= SLIDESHOW =================

    private void toggleSlideshow() {

        if (visibleImages.isEmpty()) {

            showError(
                    "Please open a folder containing images first.");

            return;
        }

        if (slideshowPlaying) {
            stopSlideshow();
            return;
        }

        slideshowPlaying = true;

        slideshowButton.setText("Pause Slideshow");
        statusLabel.setText("Slideshow is playing");

        slideshowTimer = new javax.swing.Timer(
                2500, e -> moveImage(1));

        slideshowTimer.start();
    }

    private void stopSlideshow() {

        if (slideshowTimer != null) {

            slideshowTimer.stop();
            slideshowTimer = null;
        }

        slideshowPlaying = false;

        if (slideshowButton != null) {
            slideshowButton.setText("Play Slideshow");
        }
    }

    // ================= FAVORITES =================

    private void toggleFavorite() {

        if (currentIndex < 0
                || currentIndex >= visibleImages.size()) {
            return;
        }

        File file = visibleImages.get(currentIndex);

        String path = file.getAbsolutePath();

        if (favorites.contains(path)) {

            favorites.remove(path);
            statusLabel.setText("Removed from favorites");

        } else {

            favorites.add(path);
            statusLabel.setText("Added to favorites");
        }

        saveFavorites();
        updateFavoriteButton();
        updateCounts();

        if (favoritesOnly && !favorites.contains(path)) {

            applyFilter();

        } else {

            thumbnailList.repaint();
        }
    }

    private void updateFavoriteButton() {

        if (favoriteButton == null) {
            return;
        }

        if (currentIndex >= 0
                && currentIndex < visibleImages.size()
                && favorites.contains(
                        visibleImages.get(currentIndex)
                        .getAbsolutePath())) {

            favoriteButton.setText("Favorited");

        } else {

            favoriteButton.setText("Favorite");
        }
    }

    private void updateCounts() {

        if (imageCountLabel != null) {

            imageCountLabel.setText(
                    String.valueOf(visibleImages.size()));
        }

        if (favoriteCountLabel != null) {

            favoriteCountLabel.setText(
                    "♡  " + favorites.size()
                    + " saved favorites");
        }
    }

    private void saveFavorites() {

        try {

            Files.createDirectories(
                    favoritesFile.getParent());

            Files.write(favoritesFile, favorites);

        } catch (IOException ex) {

            if (statusLabel != null) {
                statusLabel.setText(
                        "Could not save favorites.");
            }
        }
    }

    private void loadFavorites() {

        try {

            if (Files.exists(favoritesFile)) {

                favorites.addAll(
                        Files.readAllLines(favoritesFile));
            }

        } catch (IOException ex) {

            System.err.println(
                    "Could not load favorites: "
                    + ex.getMessage());
        }
    }

    // ================= FULL SCREEN =================

    private void toggleFullScreen() {

        if (!fullScreen) {

            stopSlideshow();

            previousExtendedState = getExtendedState();

            headerPanel.setVisible(false);
            sidebarPanel.setVisible(false);
            galleryHeader.setVisible(false);
            toolbarPanel.setVisible(false);
            statusPanel.setVisible(false);

            fullScreen = true;

            if (graphicsDevice.isFullScreenSupported()) {

                graphicsDevice.setFullScreenWindow(this);

            } else {

                setExtendedState(JFrame.MAXIMIZED_BOTH);
            }

        } else {

            if (graphicsDevice.getFullScreenWindow() == this) {

                graphicsDevice.setFullScreenWindow(null);
            }

            headerPanel.setVisible(true);
            sidebarPanel.setVisible(true);
            galleryHeader.setVisible(true);
            toolbarPanel.setVisible(true);
            statusPanel.setVisible(true);

            fullScreen = false;

            setExtendedState(previousExtendedState);
        }

        revalidate();
        repaint();
        imageCanvas.repaint();
    }

    // ================= KEYBOARD SHORTCUTS =================

    private void installKeyboardShortcuts() {

        JRootPane root = getRootPane();

        InputMap input = root.getInputMap(
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        ActionMap actions = root.getActionMap();

        bind(input, actions, "RIGHT",
                "next", () -> moveImage(1));

        bind(input, actions, "LEFT",
                "previous", () -> moveImage(-1));

        bind(input, actions, "ESCAPE", "escape", () -> {

            if (fullScreen) {
                toggleFullScreen();
            } else {
                stopSlideshow();
            }
        });

        bind(input, actions, "SPACE",
                "slideshow", this::toggleSlideshow);

        bind(input, actions, "ctrl EQUALS",
                "zoomIn", () -> changeZoom(0.2));

        bind(input, actions, "ctrl MINUS",
                "zoomOut", () -> changeZoom(-0.2));

        bind(input, actions, "R", "rotate", () -> {

            rotation = (rotation + 90) % 360;
            imageCanvas.repaint();
        });
    }

    private void bind(
            InputMap input,
            ActionMap actions,
            String key,
            String name,
            Runnable task) {

        input.put(KeyStroke.getKeyStroke(key), name);

        actions.put(name, new AbstractAction() {

            @Override
            public void actionPerformed(ActionEvent e) {
                task.run();
            }
        });
    }

    // ================= WELCOME SCREEN =================

    private void showWelcomeScreen() {

        titleLabel.setText("Welcome to Pixora");

        subtitleLabel.setText(
                "A beautiful space for all your memories");

        statusLabel.setText(
                "Ready - Open a folder to begin");
    }

    // ================= ERROR HANDLING =================

    private void showError(String message) {

        JOptionPane.showMessageDialog(
                this,
                message,
                "Pixora",
                JOptionPane.WARNING_MESSAGE);
    }

    // ================= APPLICATION ICON =================

    private Image createAppIcon() {

        BufferedImage icon = new BufferedImage(
                128, 128, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = icon.createGraphics();

        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        g.setColor(ACCENT);

        g.fillRoundRect(
                4, 4, 120, 120, 30, 30);

        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(7));

        g.drawRoundRect(
                24, 30, 80, 68, 12, 12);

        g.drawOval(47, 47, 34, 34);
        g.fillOval(83, 38, 9, 9);

        g.setColor(new Color(178, 210, 255));
        g.fillOval(52, 52, 24, 24);

        g.dispose();

        return icon;
    }

    // ================= MAIN METHOD =================

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {

            try {

                UIManager.setLookAndFeel(
                        UIManager.getCrossPlatformLookAndFeelClassName());

            } catch (Exception e) {

                e.printStackTrace();
            }

            Pixora app = new Pixora();
            app.setVisible(true);
        });
    }
}
