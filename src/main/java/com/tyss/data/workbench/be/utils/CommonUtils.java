package com.tyss.data.workbench.be.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Component
public class CommonUtils {


    public static String getCurrentTime(){
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");
        var date = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"));
        return (date.format(dtf));
    }

    public static void deleteDirectory(Path dir) throws IOException {
        Files.walk(dir)
                .sorted(Comparator.reverseOrder())
                .map(Path::toFile)
                .forEach(File::delete);
    }


    public static Path zipDirectory(Path sourceDirPath) throws IOException {
        Path zipFile = Files.createTempFile("report_", ".zip");

        try (ZipOutputStream zs = new ZipOutputStream(Files.newOutputStream(zipFile))) {
            Files.walk(sourceDirPath).filter(path -> !Files.isDirectory(path)).forEach(path -> {
                ZipEntry zipEntry = new ZipEntry(sourceDirPath.relativize(path).toString());
                try {
                    zs.putNextEntry(zipEntry);
                    Files.copy(path, zs);
                    zs.closeEntry();
                } catch (IOException e) {
                    throw new RuntimeException("Error zipping file: " + path, e);
                }
            });
        }

        return zipFile;
    }

    public static Path createTempDir(String prefix) throws IOException {
        return Files.createTempDirectory(prefix);
    }

    public static boolean isPatternValid(String regex) {
        if (regex == null || regex.isEmpty()) {
            return false;
        }

        try {
            Pattern.compile(regex);
            return true; // Regex is valid
        } catch (PatternSyntaxException e) {
            return false; // Regex is invalid
        }
    }




}
