public class Main {
    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> {
            QuizGUI gui = new QuizGUI();
            gui.createAndShowGUI();
        });
    }
}