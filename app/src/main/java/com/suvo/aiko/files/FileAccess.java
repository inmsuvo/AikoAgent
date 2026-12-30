package com.suvo.aiko.files;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

public final class FileAccess {

    private final Workspace workspace;
    private final SafAccess saf;

    public FileAccess(Workspace workspace, SafAccess saf) {
        this.workspace = workspace;
        this.saf = saf;
    }

    public InputStream open(String path) throws IOException {
        if (path == null || path.trim().isEmpty()) {
            throw new FileNotFoundException("Empty file path");
        }
        String p = path.trim();
        if (p.startsWith("ext:")) {
            if (saf == null) throw new FileNotFoundException("SAF access unavailable");
            return saf.open(p);
        }
        File f = workspace.resolve(p);
        if (!f.isFile()) throw new FileNotFoundException("No file in workspace: " + p);
        return new FileInputStream(f);
    }
}
