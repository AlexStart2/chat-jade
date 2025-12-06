package utils;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class HistoryManager {

    private static final String BASE_DIRECTORY = "Chat_Logs";

    //  Structure: Chat_Logs / Alice / chat_with_Bob.txt
    private static String getFilePath(String owner, String partner) {
        String folderPath = BASE_DIRECTORY + File.separator + owner;
        
        File folder = new File(folderPath);

        // create folders if they do not exist
        if (!folder.exists()) {
            boolean created = folder.mkdirs();
            if (!created) {
                System.err.println("WARNING: Could not create directory " + folderPath);
            }
        }

        // return complete path
        return folderPath + File.separator + "chat_with_" + partner + ".txt";
    }

    public static void writeLog(String owner, String partner, String content, String direction) {
        String fullPath = getFilePath(owner, partner);
        
        String timestamp = new SimpleDateFormat("[HH:mm:ss]").format(new Date());
        
        // Format: [HH:mm:ss] | DIRECTION | Content
        String entry = timestamp + " | " + direction + " | " + content;

        try (FileWriter fw = new FileWriter(fullPath, true);
             BufferedWriter bw = new BufferedWriter(fw);
             PrintWriter out = new PrintWriter(bw)) {
            out.println(entry);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static List<String> readHistory(String owner, String partner) {
        List<String> lines = new ArrayList<>();
        
        File file = new File(getFilePath(owner, partner));

        if (!file.exists()) return lines;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return lines;
    }
}