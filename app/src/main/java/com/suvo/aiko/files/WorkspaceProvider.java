package com.suvo.aiko.files;

import android.content.Context;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;

public final class WorkspaceProvider {

    private WorkspaceProvider() {}

    public static Uri uriFor(Context ctx, File file) {
        return FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", file);
    }
}
