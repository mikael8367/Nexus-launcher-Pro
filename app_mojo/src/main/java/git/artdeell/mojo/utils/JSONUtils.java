package git.artdeell.mojo.utils;

import git.artdeell.mojo.Tools;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.*;

public class JSONUtils {
    public static List<String> insertJSONValueList(List<String> args, Map<String, String> keyValueMap) {
        for (int i = 0; i < args.size(); i++) {
            args.set(i, insertSingleJSONValue(args.get(i), keyValueMap));
        }
        return args;
    }
    
    public static String insertSingleJSONValue(String value, Map<String, String> keyValueMap) {
        String valueInserted = value;
        for (Map.Entry<String, String> keyValue : keyValueMap.entrySet()) {
            valueInserted = valueInserted.replace("${" + keyValue.getKey() + "}", keyValue.getValue() == null ? "" : keyValue.getValue());
        }
        return valueInserted;
    }

    public static <T> T readFromStream(InputStream file, Class<T> clazs) throws IOException {
        try(InputStreamReader streamReader = new InputStreamReader(file)) {
            return Tools.GLOBAL_GSON.fromJson(streamReader, clazs);
        }
    }

    public static void writeToFile(File file, Object target) throws IOException {
        synchronized (JSONUtils.class) {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IOException("Failed to create directory " + parent);
            }
            // Escrita atômica: um crash no meio não corrompe o arquivo original.
            File temp = new File(file.getAbsolutePath() + ".tmp");
            try (FileWriter fileWriter = new FileWriter(temp)) {
                Tools.GLOBAL_GSON.toJson(target, fileWriter);
            }
            if (!temp.renameTo(file)) {
                if (!file.delete() || !temp.renameTo(file)) {
                    boolean ignored = temp.delete();
                    throw new IOException("Failed to write " + file);
                }
            }
        }
    }

    public static <T> T readFromFile(File file, Class<T> clazs) throws IOException {
        try(FileReader fileReader = new FileReader(file)) {
            return Tools.GLOBAL_GSON.fromJson(fileReader, clazs);
        }
    }
}
