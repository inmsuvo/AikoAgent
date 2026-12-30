package com.suvo.aiko.files;

import android.content.Context;
import android.content.UriPermission;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public final class SafAccess {

    private final Context ctx;

    public SafAccess(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public InputStream open(String extPath) throws IOException {
        if (extPath == null || !extPath.startsWith("ext:")) {
            throw new FileNotFoundException("Not an ext: path: " + extPath);
        }
        String rel = extPath.substring(4);
        while (rel.startsWith("/")) rel = rel.substring(1);
        if (rel.startsWith("content://")) {
            InputStream in = ctx.getContentResolver().openInputStream(Uri.parse(rel));
            if (in != null) return in;
            throw new FileNotFoundException("Cannot open URI: " + rel);
        }

        List<UriPermission> perms = ctx.getContentResolver().getPersistedUriPermissions();
        for (UriPermission perm : perms) {
            if (!perm.isReadPermission()) continue;
            Uri treeUri = perm.getUri();
            String treeDocId = DocumentsContract.getTreeDocumentId(treeUri);
            String candidateId = rel.isEmpty() ? treeDocId : treeDocId + "/" + rel;
            Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, candidateId);
            try {
                InputStream in = ctx.getContentResolver().openInputStream(docUri);
                if (in != null) return in;
            } catch (Exception ignored) {
            }
        }
        throw new FileNotFoundException("No granted SAF folder contains: " + extPath);
    }
}
