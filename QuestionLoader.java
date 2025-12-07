import java.io.*;
import java.util.*;

public class QuestionLoader {
    /**
     * Loads questions from a text file. Each question in the file should follow this format:
     * Question text
     * Option 1
     * Option 2
     * Option 3
     * Option 4
     * Correct option number (1-based, e.g., "1" for Option 1, "2" for Option 2, etc.)
     *
     * Example of questions.txt:
     * What is the capital of France?
     * Paris
     * London
     * Berlin
     * Madrid
     * 1
     * Which language runs in a web browser?
     * Java
     * C
     * Python
     * JavaScript
     * 4
     * Who is the creator of Python?
     * James Gosling
     * Guido van Rossum
     * Brendan Eich
     * Bjarne Stroustrup
     * 2
     *
     * @param filename The base name of the file (e.g., "questions" for "questions.txt").
     * @return A list of Question objects.
     */
    public static List<Question> loadQuestions(String filename) {
        List<Question> questions = new ArrayList<>();
        String fullFilename = filename + ".txt"; // Ensure .txt extension is used

        try (BufferedReader reader = new BufferedReader(new FileReader(fullFilename))) {
            String questionText;
            while ((questionText = reader.readLine()) != null) {
                // Skip empty lines that might appear between questions
                if (questionText.trim().isEmpty()) {
                    continue;
                }

                String[] options = new String[4];
                for (int i = 0; i < 4; i++) {
                    String optionLine = reader.readLine();
                    if (optionLine == null) {
                        System.err.println("Error: Unexpected end of file while reading options for question: " + questionText);
                        return questions; // Return partially loaded questions or throw an exception
                    }
                    options[i] = optionLine.trim();
                }

                String correctOptionLine = reader.readLine();
                if (correctOptionLine == null) {
                    System.err.println("Error: Unexpected end of file while reading correct option index for question: " + questionText);
                    return questions; // Return partially loaded questions or throw an exception
                }

                int correctOption;
                try {
                    // Line 19: Attempt to parse the integer
                    correctOption = Integer.parseInt(correctOptionLine.trim()) - 1; // Subtract 1 for 0-based index
                } catch (NumberFormatException e) {
                    System.err.println("Error: Invalid correct option format for question: '" + questionText + "'. Expected a number (1-4), got '" + correctOptionLine + "'. Skipping this question.");
                    // You could also throw a custom exception here, or just skip the malformed question.
                    // For now, we'll skip this question and continue trying to load others.
                    continue; // Skip this malformed question and try to read the next
                }

                // Basic validation for correctOption index
                if (correctOption < 0 || correctOption >= 4) {
                    System.err.println("Error: Correct option index out of bounds (0-3) for question: '" + questionText + "'. Value read was: " + (correctOption + 1) + ". Skipping this question.");
                    continue; // Skip this malformed question
                }

                questions.add(new Question(questionText.trim(), options, correctOption));
            }
        } catch (FileNotFoundException e) {
            System.err.println("Error: File not found: " + fullFilename);
            e.printStackTrace();
        } catch (IOException e) {
            System.err.println("Error reading file: " + fullFilename);
            e.printStackTrace();
        } catch (Exception e) { // Catch any other unexpected exceptions
            System.err.println("An unexpected error occurred while loading questions: " + e.getMessage());
            e.printStackTrace();
        }

        return questions;
    }
}