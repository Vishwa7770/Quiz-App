import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.List;
import javax.swing.border.EmptyBorder;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener; // Required for MouseListener
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
// Required for JColorChooser or similar if you wanted more dynamic color picking, but not used directly here.
// import javax.swing.plaf.ColorUIResource;

public class QuizGUI {
    private JFrame frame;
    private JTextArea questionArea;
    private JButton[] optionButtons;
    private List<Question> questions;
    private int currentQuestionIndex = 0;
    private int score = 0;
    private JLabel questionCounterLabel; // To show current question number / total

    // --- Modern Color Palette ---
    // These colors are designed to be appealing and work well together.
    private final Color PRIMARY_ACCENT = new Color(52, 152, 219); // A vibrant blue (e.g., for borders, primary buttons)
    private final Color SECONDARY_ACCENT = new Color(46, 204, 113); // A cheerful green (for correct answers, success states)
    private final Color DANGER_COLOR = new Color(231, 76, 60); // A warning red (for wrong answers, exit buttons)
    private final Color BACKGROUND_LIGHT = new Color(240, 243, 245); // Light gray background for main panels
    private final Color FOREGROUND_DARK = new Color(44, 62, 80); // Dark text color for readability
    private final Color BUTTON_HOVER = new Color(73, 169, 237); // Lighter blue for button hover effect
    private final Color QUESTION_BACKGROUND = new Color(255, 255, 255); // White for question area and option buttons

    // --- Animation related fields ---
    private AnimationPanel animationPanel;
    private Timer animationTimer;
    private Image flowerImage;
    private Image sadEmojiImage;
    private Image successIcon; // Icon for good score in results
    private Image averageIcon; // Icon for average score in results
    private Image failIcon;    // Icon for low score in results

    private static final int ANIMATION_NONE = 0;
    private static final int ANIMATION_CORRECT = 1;
    private static final int ANIMATION_WRONG = 2;
    private int currentAnimationState = ANIMATION_NONE;

    private List<FallingFlower> fallingFlowers;
    private int emojiDisplayCounter;

    private static final int FLOWER_COUNT = 15;
    private static final int ANIMATION_DURATION_MS = 1500; // Total duration for animations (1.5 seconds)
    private static final int EMOJI_DISPLAY_FRAMES = 90; // How many animation frames the emoji stays visible (approx 1.5 seconds at 60 FPS)

    // Using ScheduledExecutorService for delayed tasks instead of multiple Timers
    // More robust for handling delays that don't directly involve GUI repaint loops.
    private ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public QuizGUI() {
        // Load questions in the constructor, so they are ready when GUI is created.
        questions = QuestionLoader.loadQuestions("questions");
        if (questions.isEmpty()) {
            JOptionPane.showMessageDialog(null, "No questions loaded. Please check 'questions.txt'.", "Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
        // Shuffle questions for a varied experience each time the quiz starts.
        java.util.Collections.shuffle(questions);
    }

    public void createAndShowGUI() {
        frame = new JFrame("Modern Quiz Application");
        // Custom close operation to prompt user before exiting.
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent windowEvent) {
                if (JOptionPane.showConfirmDialog(frame,
                        "Are you sure you want to exit the quiz?", "Exit Quiz?",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION){
                    scheduler.shutdownNow(); // Ensure the scheduler thread pool is terminated.
                    System.exit(0);
                }
            }
        });

        frame.setSize(750, 500); // Increased size for better visibility and layout.
        frame.setMinimumSize(new Dimension(650, 450)); // Set a minimum size to prevent layout issues.
        frame.setLocationRelativeTo(null); // Center the window on the screen.

        // --- Load Images for Animations and Results ---
        try {
            // Using getClass().getResource() for robust image loading from the classpath.
            // Assumes images are in a folder named 'images' directly under the classpath root (e.g., 'src/images/').
            flowerImage = new ImageIcon(getClass().getResource("/images/flower.png")).getImage();
            sadEmojiImage = new ImageIcon(getClass().getResource("/images/sad_emoji.png")).getImage();
            successIcon = new ImageIcon(getClass().getResource("/images/trophy.png")).getImage();
            averageIcon = new ImageIcon(getClass().getResource("/images/star.png")).getImage();
            failIcon = new ImageIcon(getClass().getResource("/images/fail.png")).getImage();

            // Scale images for appropriate display size.
            if (flowerImage != null) {
                flowerImage = flowerImage.getScaledInstance(40, 40, Image.SCALE_SMOOTH);
            }
            if (sadEmojiImage != null) {
                sadEmojiImage = sadEmojiImage.getScaledInstance(100, 100, Image.SCALE_SMOOTH);
            }
            if (successIcon != null) {
                successIcon = successIcon.getScaledInstance(60, 60, Image.SCALE_SMOOTH);
            }
            if (averageIcon != null) {
                averageIcon = averageIcon.getScaledInstance(60, 60, Image.SCALE_SMOOTH);
            }
            if (failIcon != null) {
                failIcon = failIcon.getScaledInstance(60, 60, Image.SCALE_SMOOTH);
            }
        } catch (Exception e) {
            System.err.println("Error loading animation/icon images: " + e.getMessage());
            // Set images to null so we don't try to draw them if loading failed.
            flowerImage = null;
            sadEmojiImage = null;
            successIcon = null;
            averageIcon = null;
            failIcon = null;
            // Provide a user-friendly warning if images couldn't be loaded.
            JOptionPane.showMessageDialog(null, "Could not load one or more animation/result images. Please ensure 'flower.png', 'sad_emoji.png', 'trophy.png', 'star.png', 'fail.png' are in 'images/' folder, relative to your classpath (e.g., 'src/images/'). Some visual effects will be disabled.", "Image Loading Error", JOptionPane.WARNING_MESSAGE);
        }
        // --- End Load Images ---

        // Main panel for the quiz content.
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BorderLayout(25, 25)); // Generous horizontal and vertical gaps.
        mainPanel.setBorder(new EmptyBorder(25, 25, 25, 25)); // Padding around the entire content.
        mainPanel.setBackground(BACKGROUND_LIGHT); // Light gray background for a clean look.
        frame.add(mainPanel);

        // Question Counter Label at the top right.
        questionCounterLabel = new JLabel("Question 1 / " + questions.size());
        questionCounterLabel.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        questionCounterLabel.setForeground(FOREGROUND_DARK);
        questionCounterLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        // Put the counter in a sub-panel to align it right in the BorderLayout.NORTH region.
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setOpaque(false); // Make it transparent so mainPanel background shows through.
        topPanel.add(questionCounterLabel, BorderLayout.EAST);
        mainPanel.add(topPanel, BorderLayout.NORTH);


        // Question Area (JTextArea inside a JScrollPane for long questions).
        questionArea = new JTextArea();
        questionArea.setEditable(false);
        questionArea.setLineWrap(true);
        questionArea.setWrapStyleWord(true);
        questionArea.setFont(new Font("Arial", Font.BOLD, 24)); // Large, bold font for questions.
        questionArea.setForeground(FOREGROUND_DARK);
        questionArea.setBackground(QUESTION_BACKGROUND); // White background for clarity.
        questionArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PRIMARY_ACCENT.darker(), 3), // Thicker, darker accent border.
                BorderFactory.createEmptyBorder(20, 20, 20, 20) // Internal padding for text.
        ));
        JScrollPane questionScrollPane = new JScrollPane(questionArea);
        questionScrollPane.setBorder(null); // Remove the default scroll pane border for a cleaner look.


        // Options Panel with 4 buttons in a grid.
        JPanel optionsPanel = new JPanel(new GridLayout(4, 1, 18, 18)); // 4 rows, 1 column, with gaps.
        optionsPanel.setBorder(new EmptyBorder(20, 0, 0, 0)); // Top padding for options.
        optionsPanel.setBackground(mainPanel.getBackground()); // Match main panel background.
        optionButtons = new JButton[4];
        for (int i = 0; i < 4; i++) {
            final int index = i; // Needed for use in lambda expression.
            optionButtons[i] = new JButton();
            optionButtons[i].setFont(new Font("Segoe UI", Font.PLAIN, 20)); // Modern, readable font for options.
            optionButtons[i].setBackground(QUESTION_BACKGROUND); // White button background.
            optionButtons[i].setForeground(FOREGROUND_DARK);
            optionButtons[i].setFocusPainted(false); // Remove the ugly focus border.
            optionButtons[i].setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(PRIMARY_ACCENT, 2), // Primary accent border.
                    new EmptyBorder(10, 15, 10, 15) // Inner padding for text within the button.
            ));
            optionButtons[i].setCursor(new Cursor(Cursor.HAND_CURSOR)); // Hand cursor on hover to indicate clickable.

            // Custom Hover effect for buttons.
            optionButtons[i].addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent evt) {
                    JButton btn = (JButton)evt.getSource();
                    if (btn.isEnabled()) { // Only apply hover effect if the button is interactive.
                        btn.setBackground(BUTTON_HOVER);
                        btn.setForeground(Color.WHITE);
                        btn.setBorder(BorderFactory.createLineBorder(PRIMARY_ACCENT.darker(), 2));
                    }
                }
                public void mouseExited(MouseEvent evt) {
                    JButton btn = (JButton)evt.getSource();
                    if (btn.isEnabled()) { // Only revert if the button is interactive.
                        btn.setBackground(QUESTION_BACKGROUND);
                        btn.setForeground(FOREGROUND_DARK);
                        btn.setBorder(BorderFactory.createLineBorder(PRIMARY_ACCENT, 2));
                    }
                }
            });

            optionButtons[i].addActionListener(e -> checkAnswer(index)); // Attach action listener.
            optionsPanel.add(optionButtons[i]); // Add button to the options panel.
        }

        // Combine question area and options into a central panel using BoxLayout for vertical stacking.
        JPanel quizContentPanel = new JPanel();
        quizContentPanel.setLayout(new BoxLayout(quizContentPanel, BoxLayout.Y_AXIS));
        quizContentPanel.setOpaque(false); // Make it transparent.
        quizContentPanel.add(questionScrollPane);
        quizContentPanel.add(Box.createVerticalStrut(25)); // Add vertical spacing between question and options.
        quizContentPanel.add(optionsPanel);
        mainPanel.add(quizContentPanel, BorderLayout.CENTER);


        // --- Animation Panel Integration (Glass Pane) ---
        animationPanel = new AnimationPanel();
        animationPanel.setOpaque(false); // Crucial: make it transparent so it doesn't block the view of mainPanel.
        frame.setGlassPane(animationPanel); // Set it as the glass pane to overlay the entire frame.
        frame.getGlassPane().setVisible(false); // Initially hide it.

        // Initialize animation timer (approx 60 frames per second for smooth animation).
        animationTimer = new Timer(1000 / 60, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (currentAnimationState == ANIMATION_CORRECT) {
                    // Update positions of falling flowers.
                    Iterator<FallingFlower> iterator = fallingFlowers.iterator();
                    while (iterator.hasNext()) {
                        FallingFlower flower = iterator.next();
                        flower.y += flower.speed; // Move down.
                        if (flower.y > frame.getHeight()) {
                            iterator.remove(); // Remove if off-screen.
                        }
                    }
                    if (fallingFlowers.isEmpty()) {
                        stopAnimation(); // Stop animation when all flowers are off-screen.
                    }
                } else if (currentAnimationState == ANIMATION_WRONG) {
                    emojiDisplayCounter--; // Countdown for emoji display.
                    if (emojiDisplayCounter <= 0) {
                        stopAnimation(); // Stop animation when emoji display time is up.
                    }
                }
                animationPanel.repaint(); // Request repaint to show updated animation frames.
            }
        });
        // --- End Animation Panel Integration ---

        // Show the welcome screen first, which then makes the main quiz frame visible.
        showWelcomeScreen();
    }

    // --- Welcome Screen Method ---
    private void showWelcomeScreen() {
        JDialog welcomeDialog = new JDialog(frame, "Welcome to the Quiz!", true); // Modal dialog.
        welcomeDialog.setLayout(new BorderLayout(15, 15));
        welcomeDialog.setSize(450, 280);
        welcomeDialog.setLocationRelativeTo(frame); // Center relative to the main frame.
        welcomeDialog.setResizable(false);
        welcomeDialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE); // Prevent closing without starting/exiting.

        // HTML content for a nicely formatted welcome message.
        JLabel welcomeLabel = new JLabel("<html><div style='text-align: center; padding: 10px;'>" +
                                          "<h2>Welcome to the Java Quiz Application!</h2>" +
                                          "<p>Test your knowledge with these exciting questions.</p>" +
                                          "<p>Click 'Start Quiz' to begin.</p></div></html>");
        welcomeLabel.setFont(new Font("Segoe UI", Font.PLAIN, 18));
        welcomeLabel.setForeground(FOREGROUND_DARK);
        welcomeLabel.setHorizontalAlignment(SwingConstants.CENTER);
        welcomeLabel.setBorder(new EmptyBorder(20, 20, 10, 20));

        JButton startButton = new JButton("Start Quiz");
        startButton.setFont(new Font("Segoe UI", Font.BOLD, 20));
        startButton.setBackground(PRIMARY_ACCENT);
        startButton.setForeground(Color.WHITE);
        startButton.setFocusPainted(false);
        startButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        startButton.addActionListener(e -> {
            welcomeDialog.dispose(); // Close the welcome dialog.
            frame.setVisible(true); // Make the main quiz frame visible.
            showQuestion(); // Start the quiz.
        });

        JButton exitButton = new JButton("Exit");
        exitButton.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        exitButton.setBackground(DANGER_COLOR);
        exitButton.setForeground(Color.WHITE);
        exitButton.setFocusPainted(false);
        exitButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        exitButton.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(welcomeDialog,
                    "Are you sure you want to exit?", "Exit Quiz?",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION){
                scheduler.shutdownNow(); // Terminate the scheduler.
                System.exit(0); // Exit the application.
            }
        });

        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 15, 0)); // FlowLayout with horizontal gap.
        buttonPanel.setBorder(new EmptyBorder(0, 0, 20, 0)); // Bottom padding.
        buttonPanel.setBackground(welcomeDialog.getBackground()); // Match dialog background.
        buttonPanel.add(startButton);
        buttonPanel.add(exitButton);

        welcomeDialog.add(welcomeLabel, BorderLayout.CENTER);
        welcomeDialog.add(buttonPanel, BorderLayout.SOUTH);

        welcomeDialog.setVisible(true);
    }
    // --- End Welcome Screen Method ---

    private void showQuestion() {
        stopAnimation(); // Always stop any running animations before displaying a new question.

        if (currentQuestionIndex < questions.size()) {
            Question q = questions.get(currentQuestionIndex);
            questionArea.setText("Q" + (currentQuestionIndex + 1) + ": " + q.getQuestionText());
            questionCounterLabel.setText("Question " + (currentQuestionIndex + 1) + " / " + questions.size()); // Update counter.

            String[] options = q.getOptions();
            for (int i = 0; i < 4; i++) {
                // Ensure the option exists and is not empty.
                if (i < options.length && options[i] != null && !options[i].trim().isEmpty()) {
                    optionButtons[i].setText(options[i]);
                    optionButtons[i].setEnabled(true); // Enable button for interaction.
                    // Reset button appearance to default.
                    optionButtons[i].setBackground(QUESTION_BACKGROUND);
                    optionButtons[i].setForeground(FOREGROUND_DARK);
                    optionButtons[i].setBorder(BorderFactory.createLineBorder(PRIMARY_ACCENT, 2));
                    optionButtons[i].setCursor(new Cursor(Cursor.HAND_CURSOR)); // Restore hand cursor.

                    // Re-add hover listener if it was removed (e.g., when buttons were disabled after an answer).
                    // This check prevents adding duplicate listeners.
                    boolean hasHoverListener = false;
                    for (MouseListener ml : optionButtons[i].getMouseListeners()) {
                        if (ml instanceof MouseAdapter) {
                            hasHoverListener = true;
                            break;
                        }
                    }
                    if (!hasHoverListener) {
                        // Re-attach the original hover listener logic.
                        optionButtons[i].addMouseListener(new MouseAdapter() {
                            public void mouseEntered(MouseEvent evt) {
                                JButton btn = (JButton)evt.getSource();
                                if (btn.isEnabled()) {
                                    btn.setBackground(BUTTON_HOVER);
                                    btn.setForeground(Color.WHITE);
                                    btn.setBorder(BorderFactory.createLineBorder(PRIMARY_ACCENT.darker(), 2));
                                }
                            }
                            public void mouseExited(MouseEvent evt) {
                                JButton btn = (JButton)evt.getSource();
                                if (btn.isEnabled()) {
                                    btn.setBackground(QUESTION_BACKGROUND);
                                    btn.setForeground(FOREGROUND_DARK);
                                    btn.setBorder(BorderFactory.createLineBorder(PRIMARY_ACCENT, 2));
                                }
                            }
                        });
                    }

                } else {
                    optionButtons[i].setText("N/A"); // Indicate no valid option.
                    optionButtons[i].setEnabled(false); // Disable unused buttons.
                    // Style disabled buttons differently.
                    optionButtons[i].setBackground(BACKGROUND_LIGHT.darker());
                    optionButtons[i].setForeground(Color.LIGHT_GRAY);
                    optionButtons[i].setBorder(BorderFactory.createLineBorder(Color.GRAY, 1));
                    optionButtons[i].setCursor(new Cursor(Cursor.DEFAULT_CURSOR)); // Default cursor for non-interactive elements.
                    // Ensure hover listeners are removed for permanently disabled buttons.
                    for (MouseListener ml : optionButtons[i].getMouseListeners()) {
                        if (ml instanceof MouseAdapter) {
                            optionButtons[i].removeMouseListener(ml);
                        }
                    }
                }
            }
        } else {
            showQuizResult(); // If all questions are answered, show the results.
        }
    }

    private void checkAnswer(int selectedOption) {
        // Disable all buttons immediately after an answer is selected to prevent multiple clicks.
        for (JButton button : optionButtons) {
            button.setEnabled(false);
            button.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
            // Remove hover listener to prevent visual glitches on disabled buttons.
            for (MouseListener ml : button.getMouseListeners()) {
                if (ml instanceof MouseAdapter) {
                    button.removeMouseListener(ml);
                }
            }
        }

        Question q = questions.get(currentQuestionIndex);
        boolean isCorrect = (selectedOption == q.getCorrectOption());

        if (isCorrect) {
            score++;
            // Visual feedback for correct answer.
            optionButtons[selectedOption].setBackground(SECONDARY_ACCENT);
            optionButtons[selectedOption].setForeground(Color.WHITE);
            optionButtons[selectedOption].setBorder(BorderFactory.createLineBorder(SECONDARY_ACCENT.darker(), 3));
            startCorrectAnimation(); // Trigger correct animation.
        } else {
            // Visual feedback for wrong answer.
            optionButtons[selectedOption].setBackground(DANGER_COLOR);
            optionButtons[selectedOption].setForeground(Color.WHITE);
            optionButtons[selectedOption].setBorder(BorderFactory.createLineBorder(DANGER_COLOR.darker(), 3));

            // Highlight the correct answer with a slight delay if the user chose wrong.
            Timer highlightTimer = new Timer(500, new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    optionButtons[q.getCorrectOption()].setBackground(SECONDARY_ACCENT);
                    optionButtons[q.getCorrectOption()].setForeground(Color.WHITE);
                    optionButtons[q.getCorrectOption()].setBorder(BorderFactory.createLineBorder(SECONDARY_ACCENT.darker(), 3));
                    ((Timer)e.getSource()).stop(); // Stop this one-shot timer.
                }
            });
            highlightTimer.setRepeats(false);
            highlightTimer.start();

            startWrongAnimation(); // Trigger wrong animation.
        }

        // Schedule the transition to the next question after the animation duration has passed.
        scheduler.schedule(() -> {
            SwingUtilities.invokeLater(() -> { // Ensure GUI updates happen on the Event Dispatch Thread (EDT).
                currentQuestionIndex++;
                showQuestion(); // Move to the next question or show results.
            });
        }, ANIMATION_DURATION_MS, TimeUnit.MILLISECONDS);
    }

    // --- Animation Control Methods ---
    private void startCorrectAnimation() {
        if (flowerImage == null || frame.getWidth() <= 0 || frame.getHeight() <= 0) {
            // Skip animation if image failed to load or frame dimensions are not yet available.
            return;
        }

        currentAnimationState = ANIMATION_CORRECT;
        fallingFlowers = new ArrayList<>();
        Random rand = new Random();
        int imageWidth = flowerImage.getWidth(null);
        int imageHeight = flowerImage.getHeight(null);

        // Populate list with falling flowers at random positions and speeds.
        for (int i = 0; i < FLOWER_COUNT; i++) {
            int x = rand.nextInt(frame.getWidth() - imageWidth); // Random X within frame width.
            int y = -rand.nextInt(frame.getHeight() + imageHeight); // Start above the screen.
            int speed = rand.nextInt(4) + 3; // Speed between 3 and 6 pixels/frame.
            fallingFlowers.add(new FallingFlower(x, y, speed));
        }
        frame.getGlassPane().setVisible(true); // Make the animation glass pane visible.
        animationTimer.start(); // Start the animation repaint timer.
    }

    private void startWrongAnimation() {
        if (sadEmojiImage == null) {
            return; // Skip if image failed to load.
        }
        currentAnimationState = ANIMATION_WRONG;
        emojiDisplayCounter = EMOJI_DISPLAY_FRAMES; // Set how long the emoji will be visible.
        frame.getGlassPane().setVisible(true); // Make the animation glass pane visible.
        animationTimer.start(); // Start the animation repaint timer.
    }

    private void stopAnimation() {
        if (animationTimer.isRunning()) {
            animationTimer.stop(); // Stop the animation timer if it's active.
        }
        currentAnimationState = ANIMATION_NONE; // Reset animation state.
        frame.getGlassPane().setVisible(false); // Hide the animation glass pane.
        if (fallingFlowers != null) {
            fallingFlowers.clear(); // Clear any remaining flower objects.
        }
    }
    // --- End Animation Control Methods ---

    // --- Custom JPanel for Drawing Animations (Glass Pane) ---
    private class AnimationPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g); // Call JPanel's paintComponent to handle basic drawing.
            Graphics2D g2d = (Graphics2D) g;
            // Enable anti-aliasing for smoother image rendering.
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (currentAnimationState == ANIMATION_CORRECT) {
                if (flowerImage != null && fallingFlowers != null) {
                    for (FallingFlower flower : fallingFlowers) {
                        g2d.drawImage(flowerImage, flower.x, flower.y, this);
                    }
                }
            } else if (currentAnimationState == ANIMATION_WRONG) {
                if (sadEmojiImage != null && emojiDisplayCounter > 0) {
                    // Draw emoji in the center of the frame.
                    int x = (getWidth() - sadEmojiImage.getWidth(null)) / 2;
                    int y = (getHeight() - sadEmojiImage.getHeight(null)) / 2;
                    g2d.drawImage(sadEmojiImage, x, y, this);
                }
            }
        }
    }

    // --- Helper class for a single falling flower animation object ---
    private static class FallingFlower {
        int x, y;
        int speed;

        public FallingFlower(int x, int y, int speed) {
            this.x = x;
            this.y = y;
            this.speed = speed;
        }
    }
    // --- End Helper class ---

    // --- Custom JDialog for Quiz Results (Enhanced for Appeal) ---
    private void showQuizResult() {
        JDialog resultDialog = new JDialog(frame, "Quiz Results", true); // Modal dialog.
        resultDialog.setLayout(new BorderLayout(15, 15)); // Gaps for spacing.
        resultDialog.setSize(450, 300); // Set a good size for the dialog.
        resultDialog.setLocationRelativeTo(frame); // Center relative to the main quiz frame.
        resultDialog.setResizable(false); // Prevent resizing.
        resultDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE); // Allows standard close button behavior.

        // Determine performance level and set corresponding colors/icon/phrases.
        double percentage = (double) score / questions.size();
        Color panelBackgroundStart; // Start color for the gradient.
        Color panelBackgroundEnd;   // End color for the gradient.
        Image currentIcon;          // Icon to display (trophy, star, or sad).
        String resultPhrase;        // Text phrase (e.g., "Excellent Work!").
        Color resultColor;          // Color for the score text.

        if (percentage >= 0.8) { // Excellent performance (80% or more).
            panelBackgroundStart = new Color(144, 238, 144); // Light Green
            panelBackgroundEnd = new Color(60, 179, 113);   // Medium Sea Green (vibrant green)
            currentIcon = successIcon;
            resultPhrase = "Excellent Work!";
            resultColor = SECONDARY_ACCENT.darker();
        } else if (percentage >= 0.5) { // Good performance (50% to 79%).
            panelBackgroundStart = new Color(255, 250, 205); // Lemon Chiffon
            panelBackgroundEnd = new Color(255, 215, 0);    // Gold (warm yellow)
            currentIcon = averageIcon;
            resultPhrase = "Good Attempt!";
            resultColor = new Color(218, 165, 32); // Goldenrod
        } else { // Needs improvement (below 50%).
            panelBackgroundStart = new Color(255, 192, 203); // Pink
            panelBackgroundEnd = new Color(220, 20, 60);    // Crimson (strong red)
            currentIcon = failIcon;
            resultPhrase = "Keep Practicing!";
            resultColor = DANGER_COLOR.darker();
        }

        // Custom JPanel for the header with a gradient background and icon.
        JPanel headerPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g); // Call superclass method.
                Graphics2D g2d = (Graphics2D) g;
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                int w = getWidth();
                int h = getHeight();
                // Create a vertical gradient paint from start to end color.
                GradientPaint gp = new GradientPaint(0, 0, panelBackgroundStart, 0, h, panelBackgroundEnd);
                g2d.setPaint(gp);
                g2d.fillRect(0, 0, w, h); // Fill the panel with the gradient.

                // Draw the relevant icon (trophy, star, or fail).
                if (currentIcon != null) {
                    int iconX = (w - currentIcon.getWidth(null)) / 2; // Center the icon horizontally.
                    int iconY = 15; // Padding from top.
                    g2d.drawImage(currentIcon, iconX, iconY, this);
                }
            }
        };
        // Adjust FlowLayout to position the text below the icon.
        headerPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 0, currentIcon != null ? 15 + currentIcon.getHeight(null) + 5 : 20));
        headerPanel.setPreferredSize(new Dimension(resultDialog.getWidth(), 120)); // Fixed height for the header.
        headerPanel.setBorder(BorderFactory.createEmptyBorder()); // No border.

        JLabel resultPhraseLabel = new JLabel(resultPhrase);
        resultPhraseLabel.setFont(new Font("Segoe UI", Font.BOLD, 26)); // Large, bold for impact.
        resultPhraseLabel.setForeground(Color.WHITE); // White text contrasts well on the gradient.
        headerPanel.add(resultPhraseLabel);

        // Panel for displaying the score.
        JPanel scorePanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        scorePanel.setBackground(BACKGROUND_LIGHT); // Match main app background.
        scorePanel.setBorder(new EmptyBorder(10, 20, 10, 20)); // Padding.

        JLabel scoreLabel = new JLabel("Your score: " + score + " out of " + questions.size());
        scoreLabel.setFont(new Font("Segoe UI", Font.BOLD, 22)); // Larger, bold font for the score.
        scoreLabel.setForeground(resultColor); // Score color varies based on performance.
        scorePanel.add(scoreLabel);

        // Panel for action buttons (New Quiz, Exit).
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0)); // More gap between buttons.
        buttonPanel.setBorder(new EmptyBorder(0, 0, 15, 0)); // Bottom padding.
        buttonPanel.setBackground(BACKGROUND_LIGHT); // Match background.

        JButton newQuizButton = new JButton("Start New Quiz");
        newQuizButton.setFont(new Font("Segoe UI", Font.BOLD, 16));
        newQuizButton.setBackground(PRIMARY_ACCENT);
        newQuizButton.setForeground(Color.WHITE);
        newQuizButton.setFocusPainted(false);
        newQuizButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        newQuizButton.addActionListener(e -> {
            resultDialog.dispose(); // Close the results dialog.
            frame.dispose(); // Close the current main quiz frame.
            // Create and show a brand new quiz instance.
            SwingUtilities.invokeLater(() -> {
                new QuizGUI().createAndShowGUI();
            });
        });

        JButton exitButton = new JButton("Exit");
        exitButton.setFont(new Font("Segoe UI", Font.BOLD, 16));
        exitButton.setBackground(DANGER_COLOR);
        exitButton.setForeground(Color.WHITE);
        exitButton.setFocusPainted(false);
        exitButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        exitButton.addActionListener(e -> {
            resultDialog.dispose(); // Close the results dialog.
            scheduler.shutdownNow(); // Terminate the scheduler thread pool.
            frame.dispose(); // Close the main quiz frame.
            System.exit(0); // Ensure the entire application exits.
        });

        buttonPanel.add(newQuizButton);
        buttonPanel.add(exitButton);

        // Add panels to the result dialog.
        resultDialog.add(headerPanel, BorderLayout.NORTH);
        resultDialog.add(scorePanel, BorderLayout.CENTER);
        resultDialog.add(buttonPanel, BorderLayout.SOUTH);

        resultDialog.setVisible(true); // Make the results dialog visible.
    }
} // <--- This closing brace was likely the culprit for "end of file while parsing"