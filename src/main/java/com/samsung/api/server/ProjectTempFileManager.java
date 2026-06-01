package com.samsung.api.server;

import fi.iki.elonen.NanoHTTPD;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Временные файлы для {@link NanoHTTPD#IHTTPSession#parseBody} в каталоге проекта.
 * <p>
 * NanoHTTPD всегда открывает тело POST через {@code new RandomAccessFile(tempFile.getName(), "rw")},
 * поэтому in-RAM {@link TempFile} без реального пути на диске вызывает NPE/ошибки.
 * Каталог {@code data/http-tmp} создаётся явно — не зависит от {@code java.io.tmpdir}.
 */
final class ProjectTempFileManager implements NanoHTTPD.TempFileManager {
    private final File tmpDir;
    private final List<NanoHTTPD.TempFile> tempFiles = new ArrayList<>();

    /** Создаёт каталог {@code data/http-tmp} для временных файлов тела POST. */
    ProjectTempFileManager() {
        Path dir = Paths.get("data", "http-tmp").toAbsolutePath().normalize();
        tmpDir = dir.toFile();
        if (!tmpDir.exists() && !tmpDir.mkdirs()) {
            throw new IllegalStateException("Cannot create temp directory: " + tmpDir.getAbsolutePath());
        }
        if (!Files.isWritable(dir)) {
            throw new IllegalStateException("Temp directory is not writable: " + tmpDir.getAbsolutePath());
        }
    }

    /** Создаёт временный файл на диске в каталоге проекта. */
    @Override
    public NanoHTTPD.TempFile createTempFile(String filenameHint) throws Exception {
        NanoHTTPD.TempFile tempFile = new NanoHTTPD.DefaultTempFile(tmpDir);
        tempFiles.add(tempFile);
        return tempFile;
    }

    /** Удаляет все временные файлы, созданные за время обработки запроса. */
    @Override
    public void clear() {
        for (NanoHTTPD.TempFile file : tempFiles) {
            String path = null;
            try {
                path = file.getName();
                file.delete();
            } catch (Exception e) {
                // Windows sometimes keeps temp file locked briefly; avoid log spam.
                if (path != null) {
                    try {
                        new File(path).deleteOnExit();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        tempFiles.clear();
    }
}
